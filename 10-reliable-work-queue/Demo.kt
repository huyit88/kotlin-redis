import com.example.shared.RedisHelper
import io.lettuce.core.api.sync.RedisCommands
import io.lettuce.core.ScriptOutputType
import java.util.UUID 

fun main(){
    RedisHelper.withRedis(){cmds->
        cmds.flushall()
        val rwq = ReliableWorkQueue(cmds, 5, 1)
        val queue = "job"
        rwq.enqueue(queue, "job payload", "job1")
        val printStatus = {
            println("pending: ${rwq.pending(queue)} inflight: ${rwq.inflight(queue)} dead: ${rwq.deadletter(queue)}")
        } 
        printStatus()
        rwq.reserve(queue)
        printStatus()
        Thread.sleep(1000 * 5)
        rwq.requeueExpired(queue)
        printStatus()

        rwq.reserve(queue)
        printStatus()
        
        Thread.sleep(1000 * 5)
        rwq.requeueExpired(queue)
        printStatus()
        
    }
}

data class ReservedJob(
    val jobId: String,
    val status: String,
    val retry: Int,
    val created: Long,
    val payload: String
){}

class ReliableWorkQueue(
    val cmds: RedisCommands<String, String>,
    val timeout: Int, 
    val maxRetries: Int
){
    private fun jobKey(q: String, jId: String) = "rq:$q:job:$jId"
    private fun jobKeyPrefix(q: String) = "rq:$q:job:" 
    private fun inflightKey(q: String) = "rq:$q:inflight" // use sorted set with score deadline
    private fun pendingKey(q: String) = "rq:$q:pending" // use list in redis
    private fun deadKey(q: String) = "rq:$q:dead" // use list in redis

    fun requeueExpired(queue: String){
        val now = System.currentTimeMillis().toDouble()
        val expiredJobIds: List<String> = cmds.zrangebyscore(inflightKey(queue), 
            Double.NEGATIVE_INFINITY, now)

        for(jobId in expiredJobIds){
            val retry = retryCount(queue, jobId)
            cmds.multi()
            cmds.zrem(inflightKey(queue), jobId)
            if(retry >= maxRetries){
                cmds.rpush(deadKey(queue), jobId)                
            }else{
                cmds.hset(jobKey(queue, jobId), mapOf(
                    "retry" to (retry+1).toString(), 
                    "status" to "pending"
                ))
                cmds.rpush(pendingKey(queue), jobId)
            }
            val execRes = cmds.exec()
            if(execRes!=null && !execRes.wasDiscarded()){ "Transaction failed" }
        }
    }

    fun ack(queue: String, jobId: String){
        val jk = jobKey(queue, jobId)
        cmds.multi()
        cmds.del(jk)
        cmds.zrem(inflightKey(queue), jobId)
        val execRes = cmds.exec()
        require(execRes!=null && !execRes.wasDiscarded()){ "Enqueue transaction failed" }
    }

    fun deadletter(queue: String) : Int{
        val key = deadKey(queue)
        return cmds.llen(key).toInt()
    }

    fun inflight(queue: String) : Int{
        val key = inflightKey(queue)
        return cmds.zcard(key).toInt()
    }

    fun pending(queue: String) : Int{
        val key = pendingKey(queue)
        return cmds.llen(key).toInt()
    }

    fun retryCount(queue: String, jobId: String) : Int{
        val jk = jobKey(queue, jobId)
        return cmds.hget(jk, "retry")?.toIntOrNull() ?: 0
    }

    fun reserve(queue: String): ReservedJob?{
        requeueExpired(queue)
        val deadline = System.currentTimeMillis() + timeout * 1000

        val script = """
        local pending = KEYS[1]
        local inflight = KEYS[2]
        local jobKeyPref = KEYS[3]
        local deadline = ARGV[1]

        local id = redis.call("LPOP", pending)
        if not id then 
            return nil
        end

        
        local jk = jobKeyPref .. id 
        redis.call("ZADD", inflight, deadline, id)
        redis.call("HSET", jk, 'status', 'inflight', 'deadline', tostring(deadline))
        
        local payload = redis.call("HGET", jk, 'payload') or ''
        local retry = redis.call("HGET", jk, 'retry') or '0'
        local created = redis.call("HGET", jk, 'created') or '0'
        
        return { id, payload, retry, created}
        """.trimIndent()
        
        val res: List<String>? = cmds.eval(script, 
            ScriptOutputType.MULTI,
            arrayOf(pendingKey(queue), inflightKey(queue), jobKeyPrefix(queue)),
            deadline.toString())
        
        if(res == null) return null

        val jobId = res[0]
        val payload = res[1]
        val retry = res[2].toInt()
        val created = res[3].toLong()

        return ReservedJob(
            jobId = jobId,
            payload = payload,
            status = "inflight",
            retry = retry,
            created= created,
        )
    }

    fun enqueue(queue: String, jobPayload: String, jobId: String?) : String {
        val jId = jobId ?: UUID.randomUUID().toString()
        val jKey = jobKey(queue, jId)

        if(cmds.exists(jKey) == 1L) return jId

        val now = System.currentTimeMillis().toString()

        cmds.multi()
        cmds.hset(jKey, mapOf(
            "jobId" to jId,
            "payload" to jobPayload,
            "retry" to "0",
            "created" to now ,
            "status" to "pending",
        ))

        cmds.rpush(pendingKey(queue), jId)
        val execRes = cmds.exec()
        require(execRes!=null && !execRes.wasDiscarded()) { "Enqueue transaction failed" }

        return jId
    }

}
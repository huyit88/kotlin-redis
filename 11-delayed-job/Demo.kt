import io.lettuce.core.api.sync.RedisCommands
import io.lettuce.core.ScriptOutputType
import com.example.shared.RedisHelper
import java.util.UUID 

fun main(){
    RedisHelper.withRedis(){cmds->
        cmds.flushall()
        val dj = DelayedJob(cmds, 10)
        val q = "job"
        val printRes={println("pendingCount: ${dj.pendingCount(q)} - inflightCount: ${dj.inflightCount(q)}")}
        dj.schedule(q, "job1", System.currentTimeMillis() + 5_000, "job1")
        dj.schedule(q, "job2", System.currentTimeMillis() + 10_000, "job2")
        dj.schedule(q, "job3", System.currentTimeMillis() + 10_000, "job3")
        dj.claimDue(q, 5)
        printRes()

        Thread.sleep(5000)
        dj.claimDue(q, 5)
        printRes()

        Thread.sleep(5000)
        dj.claimDue(q, 5)
        printRes()

        Thread.sleep(10000)
        dj.requeueExpired(q)
        printRes()
    }
}

data class ReservedJob(
    val jobId: String,
    val jobPayload: String,
    val created: Long,
    val status: String,
    val runAt: Long
){}

class DelayedJob(val cmds: RedisCommands<String, String>, val timeoutInSeconds: Int){
    private fun jobKey(q: String, jobId: String) = "dj:$q:job:$jobId" // use hash map
    private fun jobKeyPrefix(q: String) = "dj:$q:job:" // use hash map
    private fun queueKey(q: String) = "dj:$q" // use sorted list with time score
    private fun inflightKey(q: String) = "dj:$q:inflight" // use sorted list with time score

    fun ack(queue: String, jobId: String){
        val jk = jobKey(queue, jobId)
        val ik = inflightKey(queue)
        cmds.multi()
        cmds.del(jk)
        cmds.zrem(ik, jobId)
        
        val execRes = cmds.exec()
        require(execRes!=null && !execRes.wasDiscarded()){"ack transaction failed"}
    }

    fun inflightCount(queue: String): Int {
        return cmds.zcard(inflightKey(queue)).toInt()
    }

    fun pendingCount(queue: String): Int {
        return cmds.zcard(queueKey(queue)).toInt()
    }

    fun schedule(queue: String, jobPayload: String, runAt: Long, jobId: String){
        val jk = jobKey(queue, jobId)
        if(cmds.exists(jk) == 1L) return
        
        val qk = queueKey(queue)        
        val now = System.currentTimeMillis()
        cmds.multi()
        cmds.zadd(qk, runAt.toDouble(), jobId)
        cmds.hset(jk, mapOf(
            "status" to "pending",
            "payload" to jobPayload,
            "created" to now.toString(),
            "runAt" to runAt.toString()
        ))
        val execRes = cmds.exec()
        require( execRes!=null && !execRes.wasDiscarded()){"schedule transaction failed"}
    }

    fun requeueExpired(queue: String): Int{
        val qk = queueKey(queue)
        val ik = inflightKey(queue)
        val jkPrefix = jobKeyPrefix(queue)
        val now = System.currentTimeMillis()

        val script = """
            local qk       = KEYS[1]
            local ik       = KEYS[2]
            local jkPrefix = KEYS[3]
            local now      = tonumber(ARGV[1])

            -- expired = deadline <= now
            local expired = redis.call('ZRANGEBYSCORE', ik, '-inf', now)
            for i = 1, #expired do
                local jobId = expired[i]
                local jobKey = jkPrefix .. jobId
                redis.call('ZREM', ik, jobId)
                -- reinsert into due queue as immediately claimable
                redis.call('ZADD', qk, now, jobId)
                redis.call('HSET', jobKey, 'status', 'pending')
            end
            return #expired
        """.trimIndent()
        val res: Long? = cmds.eval(script, ScriptOutputType.INTEGER,
            arrayOf(qk, ik, jkPrefix),
            now.toString()        
        )
        return res?.toInt() ?: 0
    }

    fun claimDue(queue: String, limit: Int): List<ReservedJob>{
        val qk = queueKey(queue)
        val inflightKey = inflightKey(queue)
        val now = System.currentTimeMillis()
        val deadline = now + (timeoutInSeconds * 1000)

        val script = """
        local queueKey = KEYS[1]
        local inflightKey = KEYS[2]
        local jobKeyPref = KEYS[3]

        local now = tonumber(ARGV[1])
        local deadline = tonumber(ARGV[2])
        local limit      = tonumber(ARGV[3])

        local out = {}
        local dueJobs = redis.call('ZRANGEBYSCORE', queueKey, '-inf', now, 'LIMIT', 0, limit)        
        for i = 1,#dueJobs do 
            local jobId = dueJobs[i]
            local jobKey = jobKeyPref..jobId
            local runAt = redis.call('ZSCORE', queueKey, jobId)

            redis.call('ZADD', inflightKey, deadline, jobId)
            redis.call('ZREM', queueKey, jobId)
            redis.call('HSET', jobKey, 'status', 'inflight', 'deadline', tostring(deadline))

            local payload = redis.call('HGET', jobKey, 'payload') or ''
            local created = redis.call('HGET', jobKey, 'created') or '0'
            table.insert(out, {jobId, runAt or '0', payload, 'inflight', created})
        end
        return out 
        """.trimIndent()

        val res: List<List<String>>? = cmds.eval(script, 
            ScriptOutputType.MULTI,
            arrayOf(qk, inflightKey, jobKeyPrefix(queue)),
            now.toString(), deadline.toString(), limit.toString())
        if(res == null || res.isEmpty()) return emptyList()

        val list = mutableListOf<ReservedJob>()
        for(items in res){
            list.add(ReservedJob(
                jobId = items[0],
                runAt = items[1].toLong(),
                jobPayload = items[2],
                status = items[3],
                created= items[4].toLong(),
            ))
        }
        return list
    }
}
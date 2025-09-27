import com.example.shared.RedisHelper
import io.lettuce.core.api.sync.RedisCommands
import io.lettuce.core.ScriptOutputType
import java.util.UUID

fun main(){
    RedisHelper.withRedis(){cmds->
        cmds.flushall()
        val dl = DistributedLock(cmds)
        val lockToken = dl.tryLock("u1", 2000)
        println("token: $lockToken")

        val unlock = dl.unlock("u1", lockToken!!)
        println("unlock token: $unlock")
    }
}

class DistributedLock(val cmds: RedisCommands<String,String>){
    private fun key(resource: String) = "dl:resource:$resource"

    fun tryLock(resource: String, ttlMs: Long): String?{
        val script = """
            local k = KEYS[1]
            local token = ARGV[1]
            local ttlMs = tonumber(ARGV[2])

            local ok = redis.call('set', k, token, 'NX', 'PX', ttlMs)
            if ok then return 1 else return 0 end 
        """.trimIndent()
        val token = UUID.randomUUID().toString()
        val res: Long? = cmds.eval(script, ScriptOutputType.INTEGER, 
            arrayOf(key(resource)),
            token, 
            ttlMs.toString()
            )
        return if (res == 1L) token else null
    }

    fun unlock(resource: String, token: String): Boolean{
        val script = """
            local key = KEYS[1]
            local token = ARGV[1]
            if redis.call('get', key) == token then 
                redis.call('del', key)
                return 1
            else
                return 0
            end

        """.trimIndent()
        val res: Long? = cmds.eval(script, ScriptOutputType.INTEGER, 
            arrayOf(key(resource)),
            token
            )
        return res == 1L
    }
}

class RedLock(
    val nodeCmds:List<RedisCommands<String,String>>,
    val clockSkewMs: Long
    ){
    private fun key(resource: String) = "rl:resource:$resource"

    fun tryLock(resource: String, ttlMs: Long): String?{        
        val token = UUID.randomUUID().toString()        
        val start = System.currentTimeMillis()
        val success = nodeCmds.count{it.eval(script, ScriptOutputType.INTEGER, 
            arrayOf(key(resource)),
            token, 
            ttlMs.toString()) != null}
        
        val elapsed = System.currentTimeMillis() - start
        val majority = (nodeCmds.size / 2) + 1
        val validity = (elapsed - ttlMs) > clockSkewMs
        return if(success > majority && validity) token 
        else{
            unlock(resource, token)
            null
        }
    }

    fun unlock(resource: String, token: String){
        val script = """
            if redis.call('get', KEYS[1]) === ARGV[1] then 
                return redis.call('del', KEYS[1])
            else 
                return 0
            end
        """.trimIndent()
        nodeCmds.forEach{ it.eval<Long>(script, ScriptOutputType.INTEGER, arrayOf(key(resource), token))}
    }

}
import io.lettuce.core.api.sync.RedisCommands
import io.lettuce.core.ScriptOutputType 
import io.lettuce.core.SetArgs
import com.example.shared.RedisHelper

fun main(){
    RedisHelper.withRedis(){cmds->
        cmds.flushall()
        val ca = CacheAside(cmds)
        val key = "key"
        val loader:()-> String = {"data"}
        val cache = ca.get(key, loader)
        val cache2 = ca.get(key, loader)

        println(cache)
        println(cache2)
    }
}

class CacheAside(
    val cmds: RedisCommands<String, String>,
    val ttlInSeconds: Int = 30,
    val lockMs: Long = 5000L,
){
    private fun expiredKey(k: String) = "ca:$k:meta" // store expired time
    private fun valueKey(k: String) = "ca:$k" // store value
    private fun lockKey(k: String) = "ca:$k:lock" // hold lock flag

    fun invalidate(key: String){
        val vk = valueKey(key)
        val ek = expiredKey(key)

        cmds.del(vk, ek)
    }

    fun set(key: String, value: String, ttlInSeconds: Int){
        val vk = valueKey(key)
        val ek = expiredKey(key)
        val expiresAt = System.currentTimeMillis() + ttlInSeconds * 1000
        val ttl = ttlInSeconds.toLong()

        cmds.setex(vk, ttl, vk)
        cmds.setex(ek, ttl, expiresAt.toString())
    }

    fun get(key: String, loader: ()->String): String{
        val vk = valueKey(key)
        val lk = lockKey(key)
        val ek = expiredKey(key)

        val now = System.currentTimeMillis()    
        val expired = cmds.get(ek)?.toLongOrNull() ?: 0L        
        if(expired > now){
            return cmds.get(vk)
        }

        val locked = cmds.set(lk, "true", SetArgs().nx().px(lockMs)) != null
        if(!locked){
            val stale = cmds.get(vk)
            if(stale != null) return stale

            Thread.sleep(50) // brief wait then read
            return cmds.get(vk)
        }
        try{            
            val value = loader()
            val expiredAt = (now + ttlInSeconds * 1000)
            cmds.setex(vk, ttlInSeconds.toLong(), value)
            cmds.setex(ek, ttlInSeconds.toLong(),  now.toString())
            return value
        }finally{
            cmds.del(lk)
        }
    }
}
import com.example.shared.RedisHelper
import io.lettuce.core.api.sync.RedisCommands

class CRDTCounter(
    val cmds: RedisCommands<String,String>
){
    private fun incrKey(c: String) = "crdt:incr:$c"
    private fun decrKey(c: String) = "crdt:decr:$c"

    fun incr(counter: String, region: String, delta: Long = 1L):Long{
        require(delta > 0){"delta must be greater then 0"}
        return cmds.hincrby(incrKey(counter), region, delta)
    }

    fun decr(counter: String, region: String, delta: Long = 1L):Long{
        require(delta > 0){"delta must be greater then 0"}
        return cmds.hincrby(decrKey(counter), region, delta)
    }

    fun value(counter: String):Long{
        val incrSum = cmds.hvals(incrKey(counter)).sumOf{it.toLongOrNull() ?: 0L}
        val decrSum = cmds.hvals(decrKey(counter)).sumOf{it.toLongOrNull() ?: 0L}
        return incrSum -  decrSum
    }

    fun mergeFromRemote(counter: String, remoteCmds: RedisCommands<String,String>): Long{        
        mergeKeyByChoosingMaxValue(incrKey(counter), remoteCmds)
        mergeKeyByChoosingMaxValue(decrKey(counter), remoteCmds)
        return value(counter)
    }

    private fun mergeKeyByChoosingMaxValue(key:String, remoteCmds: RedisCommands<String,String>){
        val keyValueRemote = remoteCmds.hgetall(key)
        if(keyValueRemote.isNotEmpty()){
            keyValueRemote.forEach{ (region,valStr) -> 
                val rVal = valStr.toLongOrNull() ?: 0L
                val lVal = cmds.hget(key, region)?.toLongOrNull() ?: 0L
                if (rVal > lVal) {
                    cmds.hset(key, mapOf(region to rVal.toString()))
                }
            }
        }
    }
}

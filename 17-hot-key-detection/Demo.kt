import com.example.shared.RedisHelper
import io.lettuce.core.api.sync.RedisCommands
import io.lettuce.core.Range
import io.lettuce.core.Limit
fun main(){
    RedisHelper.withRedis(){cmds->
        cmds.flushall()
        
        val hkd = HotKeyDetection(cmds, 60, 10)
        val key1 = "order:1"
        val key2 = "order:2"

        for(i in 0..20) hkd.recordKey(key1)

        hkd.recordKey(key2)

        val isKey1Hot = hkd.isHot(key1)
        val isKey2Hot = hkd.isHot(key2)

        println("key1: ${isKey1Hot} - key2: ${isKey2Hot}")

        val hots = hkd.getHotKeys(10)
        hots.forEach{println("${it.first}: ${it.second}")}
    }
}

class HotKeyDetection(
    val cmds: RedisCommands<String,String>, 
    val ttlSeconds: Long, 
    val threshold: Int
    ){
    private fun detectKey(key: String) = "hkd:$key"
    private val scoresKey = "hkd:score.list"

    fun recordKey(key: String){
        val dk = detectKey(key)
        val res = cmds.incr(dk)
        if(res == 1L){
            cmds.expire(dk, ttlSeconds)
        }
        if(res >= threshold){
            cmds.zadd(scoresKey, res.toDouble(), dk)
        }
    }

    fun getHotKeys(topN: Int): List<Pair<String, Long>>{
        val res = cmds.zrevrangebyscoreWithScores(scoresKey, Range.unbounded(), Limit.from(topN.toLong()))
        return res.map{sv -> sv.value to sv.score.toLong()}
    }

    fun isHot(key: String): Boolean{
        val res = cmds.get(detectKey(key)).toLongOrNull() ?: 0L
        return res > threshold
    }
}
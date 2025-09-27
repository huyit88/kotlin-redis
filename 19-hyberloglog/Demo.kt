import com.example.shared.RedisHelper
import io.lettuce.core.api.sync.RedisCommands 

fun main(){
    RedisHelper.withRedis(){cmds->
        cmds.flushall()
        val pc = ProbabilisticCounting(cmds)

        for(i in 1..1000) pc.addEvent("hll:day1", "u0${i}")
        for(i in 800..2000) pc.addEvent("hll:day2", "u0${i}")

        val count1 = pc.count("hll:day1")
        val count2 = pc.count("hll:day2")

        println("count hll:day1:${count1}")
        println("count hll:day2:${count2}")

        pc.merge("hll:all", listOf("hll:day1", "hll:day2"))
        val countAll = pc.count("hll:all")
        println("count hll:all:${countAll}")

    }
}

class ProbabilisticCounting(
    val cmds: RedisCommands<String,String>
){
    fun addEvent(key: String, userId: String){
        cmds.pfadd(key, userId)
    }

    fun count(key: String): Long{
        return cmds.pfcount(key)
    }

    fun merge(intoKey: String, keys: List<String>){
        cmds.pfmerge(intoKey, *keys.toTypedArray())
    }
}
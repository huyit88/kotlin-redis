import com.example.shared.RedisHelper
import io.lettuce.core.api.sync.RedisCommands
import io.lettuce.core.Range
import io.lettuce.core.Limit

fun main(){
    RedisHelper.withRedis(){cmds ->
        cmds.flushall()

        val lb = LeaderBoard(cmds)

        lb.recordScore("p1", 1.0)
        lb.recordScore("p2", 2.0)
        lb.recordScore("p3", 3.0)
        lb.recordScore("p4", 4.0)
        lb.recordScore("p5", 5.0)

        println("rank of p4:" + lb.rank("p4"))

        lb.top(2).forEach{ println("Top: ${it.first}:${it.second}")}

        lb.around("p4",1).forEach{ println("Around:${it.first}:${it.second}")}
    }
}

class LeaderBoard(val cmds: RedisCommands<String,String>){
    private val key = "lb:scores"

    fun recordScore(playerId: String, score: Double){
        cmds.zadd(key, score, playerId)
    }

    fun rank(playerId: String): Long?{
        val idx = cmds.zrevrank(key, playerId) ?: return null
        return idx + 1
    }

    fun top(n: Int): List<Pair<String, Double>>{
        val res = cmds.zrevrangebyscoreWithScores(key, Range.unbounded(), Limit.from(n.toLong()))
        return res.map{sv -> sv.value to sv.score}
    }

    fun around(playerId: String, radius: Int): List<Pair<String,Double>>{
        val rank = cmds.zrevrank(key, playerId) ?: return emptyList()

        val start = (rank-radius).coerceAtLeast(0)
        var end = rank + radius

        val res = cmds.zrevrangeWithScores(key, start, end)
        return res.map{sv -> sv.value to sv.score}
    }
}
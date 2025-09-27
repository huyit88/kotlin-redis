import io.lettuce.core.RedisClient
import com.example.shared.RedisConfig

fun main() {
    RedisClient.create(RedisConfig.CONN).use { client ->
        client.connect().use { conn ->
            val cmds = conn.sync()
            val visits = cmds.incr("home:visits")
            println("Total visits: $visits")
        }
    }
}

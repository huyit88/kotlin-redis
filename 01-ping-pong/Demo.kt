import io.lettuce.core.RedisClient
import io.lettuce.core.api.sync.RedisCommands
import com.example.shared.RedisConfig

fun main() {
    pingV1()
    pingV2()
}

private fun pingV1(){
    val client = RedisClient.create(RedisConfig.CONN)
    val connection = client.connect()
    val cmd: RedisCommands<String, String> = connection.sync()

    println(cmd.ping())

    connection.close()
    client.shutdown()
}
private fun pingV2() {
    RedisClient.create(RedisConfig.CONN).use { client ->
        client.connect().use { conn ->
            val cmd = conn.sync()
            println(cmd.ping())
        }
    }
}

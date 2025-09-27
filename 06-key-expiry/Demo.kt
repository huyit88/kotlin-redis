import com.example.shared.RedisHelper
import kotlinx.coroutines.*

const val KEY = "user:123:profile"

fun main() = runBlocking {
    RedisHelper.withRedisSuspend { cmds ->
        // suspending calls are safe here
        cmds.setex(KEY, 5, "John Doe").get()

        delay(2000) // coroutine-friendly delay instead of Thread.sleep
        println(cmds.ttl(KEY).get())

        delay(5_000)
        println(cmds.get(KEY).get())
    }
}
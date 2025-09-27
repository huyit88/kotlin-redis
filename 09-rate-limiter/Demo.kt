import com.example.shared.RedisHelper
import io.lettuce.core.api.sync.RedisCommands
import io.lettuce.core.SetArgs

fun main(){
    RedisHelper.withRedis(){cmds->
        cmds.flushall()
        val rateLimiter = RedisRateLimiter(cmds, 5, 2)
        var res = rateLimiter.allowFixed("user1")
        println("call 1: "+res.toString())
        res = rateLimiter.allowFixed("user1")
        println("call 2: "+res.toString())
        res = rateLimiter.allowFixed("user1")
        println("call 3: "+res.toString())

        res = rateLimiter.allowSliding("user2")
        println("call at 0s: "+res.toString())
        
        Thread.sleep(3000)
        res = rateLimiter.allowSliding("user2")
        println("call at 3s: "+res.toString())
        
        Thread.sleep(1000)
        res = rateLimiter.allowSliding("user2")
        println("call at 4s: "+res.toString())

        Thread.sleep(3000)
        res = rateLimiter.allowSliding("user2")
        println("call at 6s: "+res.toString())
        
        
    }
}

data class RateLimiterDecision(
 val allowed: Boolean,
 val remaining: Int,
 val resetInSeconds: Int,
 val reason: String? = null
)

interface RateLimiter{
    fun allowFixed(userId: String): RateLimiterDecision
    fun allowSliding(userId: String): RateLimiterDecision
}

class RedisRateLimiter(
    val cmds: RedisCommands<String,String>,
    val windowInSeconds: Int, 
    val maxRequest: Int,
    ) : RateLimiter{

    private fun fixedKey(userId: String) = "rl:fixed:$userId"
    private fun slidingKey(userId: String) = "rl:sliding:$userId"

    override fun allowFixed(userId: String): RateLimiterDecision {
        val bucket = (System.currentTimeMillis() / 1000) / windowInSeconds
        val key = "rl:fixed:$userId:$bucket"
        val newCount = cmds.incr(key)                 // atomic counter
        if (newCount == 1L) cmds.expire(key, windowInSeconds.toLong())
        val ttl = cmds.ttl(key).coerceAtLeast(0)
        val allowed = newCount <= maxRequest
        val remaining = (maxRequest - newCount).toInt().coerceAtLeast(0)
        return RateLimiterDecision(
            allowed = allowed,
            remaining = remaining,
            resetInSeconds = ttl.toInt(),
            reason = if (!allowed) "limit_exceeded" else null
        )
    }


    override fun allowSliding(userId: String): RateLimiterDecision {
        val key = "rl:sliding:$userId"
        val now = System.currentTimeMillis()
        val windowMs = windowInSeconds * 1000L

        // add current attempt
        cmds.rpush(key, now.toString())

        // prune old entries from head
        var oldest = cmds.lindex(key, 0)?.toLong() ?: now
        while (now - oldest >= windowMs) {
            cmds.lpop(key)
            oldest = cmds.lindex(key, 0)?.toLong() ?: now
        }

        val count = cmds.llen(key).toInt()
        val resetMs = (oldest + windowMs - now).coerceAtLeast(0)
        val resetSec = kotlin.math.ceil(resetMs / 1000.0).toInt().coerceAtLeast(0)

        return if (count > maxRequest) {
            // revert this attempt to keep accurate log
            cmds.rpop(key)
            RateLimiterDecision(
                allowed = false,
                remaining = 0,
                resetInSeconds = resetSec,
                reason = "limit_exceeded"
            )
        } else {
            // keep the list tidy
            cmds.expire(key, windowInSeconds.toLong())
            RateLimiterDecision(
                allowed = true,
                remaining = (maxRequest - count).coerceAtLeast(0),
                resetInSeconds = resetSec
            )
        }
    }

    fun allowSlidingWithLua(userId: String): RateLimiterDecision {
        val key = "rl:slide:$userId"
        val now = System.currentTimeMillis()
        val windowMs = windowInSeconds * 1000L
        val member = "$now:${java.util.UUID.randomUUID()}"

        val script = """
        local key      = KEYS[1]
        local now      = tonumber(ARGV[1])
        local windowMs = tonumber(ARGV[2])
        local limit    = tonumber(ARGV[3])
        local member   = ARGV[4]

        -- drop old
        redis.call('ZREMRANGEBYSCORE', key, 0, now - windowMs)

        -- add this attempt
        redis.call('ZADD', key, now, member)

        -- count in window
        local cnt = redis.call('ZCOUNT', key, now - windowMs + 1, now)

        -- compute reset (when oldest falls out)
        local oldest = redis.call('ZRANGE', key, 0, 0, 'WITHSCORES')
        local oldestScore = oldest[2]
        local resetMs = 0
        if oldestScore then
        resetMs = math.max(0, (tonumber(oldestScore) + windowMs) - now)
        end

        if cnt > limit then
        -- revert the added attempt to keep log accurate
        redis.call('ZREM', key, member)
        return {0, 0, resetMs, 'limit_exceeded'}
        else
        -- keep key tidy (optional)
        redis.call('PEXPIRE', key, windowMs)
        local remaining = limit - cnt
        return {1, remaining, resetMs, ''}
        end
        """

        val res: List<Long> = cmds.eval(
            script,
            io.lettuce.core.ScriptOutputType.MULTI,
            arrayOf(key),
            now.toString(), windowMs.toString(), maxRequest.toString(), member
        )

        val allowed = res[0] == 1L
        val remaining = res[1].toInt()
        val resetSeconds = kotlin.math.ceil(res[2] / 1000.0).toLong()
        val reason = if (!allowed) "limit_exceeded" else ""

        return RateLimiterDecision(
            allowed = allowed,
            remaining = remaining,
            resetInSeconds = resetSeconds.toInt(),
            reason = reason
        )
    }


}
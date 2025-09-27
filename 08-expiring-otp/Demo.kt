import com.example.shared.RedisHelper
import io.lettuce.core.api.sync.RedisCommands
import io.lettuce.core.SetArgs
import io.lettuce.core.ScriptOutputType
import java.security.SecureRandom
import kotlin.math.max

fun main(){
    RedisHelper.withRedis(){cmds->
        val target = "user1"
        val otpService = OtpService(cmds)
        val otp = otpService.generateOtp(target)

        println("Otp: $otp")
        var checked = otpService.verifyOtp(target, "wrong-otp")
        println("checked: $checked")
        println("remaining: " + otpService.remainingAttempts(target))

        checked = otpService.verifyOtp(target, otp)
        println("checked: $checked")
        println("remaining: " + otpService.remainingAttempts(target))
        
    }
}

class OtpService(
    private val cmds: RedisCommands<String, String>,
    private val ttlInSeconds: Int = 60,
    private val cooldownInSeconds: Int = 30,
    private val maxAttempts: Int = 5,
    private val codeLength: Int = 6
) {
    private fun codeKey(target: String) = "otp:$target:code"
    private fun cooldownKey(target: String) = "otp:$target:cooldown"
    private fun failKey(target: String) = "otp:$target:failCount"

    fun generateOtp(target: String): String {
        // Enforce cooldown atomically: SET NX EX
        val setArgs = SetArgs().nx().ex(cooldownInSeconds.toLong())
        val cdRes = cmds.set(cooldownKey(target), "1", setArgs)
        if (cdRes == null) {
            throw IllegalStateException("OTP already created; please wait for cooldown")
        }

        val otp = randomNumeric(codeLength)

        cmds.setex(codeKey(target), ttlInSeconds.toLong(), otp)
        cmds.setex(failKey(target), ttlInSeconds.toLong(), "0")

        return otp
    }

    fun verifyOtp(target: String, otp: String): Boolean {
        // If no active OTP, return false without counting
        val current = cmds.get(codeKey(target))
        if (current == null) return false

        // Lockout check
        val fails = (cmds.get(failKey(target)) ?: "0").toInt()
        if (fails >= maxAttempts) {
            throw IllegalStateException("Exceeded maximum attempts")
        }

        // Atomic "check & delete" via Lua
        val script = """
            local k = KEYS[1]
            local f = KEYS[2]
            local expected = ARGV[1]
            local v = redis.call('GET', k)
            if not v then
              return 0
            end
            if v == expected then
              redis.call('DEL', k)
              redis.call('DEL', f)
              return 1
            else
              return -1
            end
        """.trimIndent()

        val result: Long = cmds.eval(script, ScriptOutputType.INTEGER, 
            arrayOf(codeKey(target), failKey(target)), 
            otp)

        return when (result) {
            1L -> true                       // matched & consumed
            0L -> false                      // OTP disappeared between GET and EVAL (treat as no active OTP)
            -1L -> {                         // mismatch → increment failCount (and align TTL to remaining OTP TTL)
                val newFails = cmds.incr(failKey(target))
                // ensure failKey TTL matches remaining OTP TTL if not set
                val ttl = cmds.ttl(codeKey(target))
                if (ttl > 0 && cmds.ttl(failKey(target)) < 0) {
                    cmds.expire(failKey(target), ttl)
                }
                false
            }
            else -> false
        }
    }

    fun remainingAttempts(target: String): Int {
        val fails = (cmds.get(failKey(target)) ?: "0").toInt()
        return max(0, maxAttempts - fails)
    }

    // ---- Helpers ----
    private val secureRandom = SecureRandom()

    private fun randomNumeric(len: Int): String {
        // zero-padded numeric OTP (e.g., 6 digits)
        val bound = Math.pow(10.0, len.toDouble()).toInt() // safe for len <= 9
        val n = secureRandom.nextInt(bound)
        return n.toString().padStart(len, '0')
    }
}
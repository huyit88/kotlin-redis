
# ✅ Challenge: Expiring OTP with One-Time Verification

## What you’ll build

A Kotlin service using Lettuce that supports:

1. **generateOtp(target, ttlSeconds, length = 6): String**

   * Create a numeric OTP of given `length`.
   * Store it in Redis with TTL.
   * Overwrite any previous unverified OTP for the same `target`.
   * Return the OTP (in real life you’d SMS/email it—here just return for tests).

2. **verifyOtp(target, code): Boolean**

   * Return `true` if `code` matches the currently active OTP for `target`.
   * **Consume exactly once**: a successful verification must delete/consume the OTP so it can’t be reused.
   * On mismatch, keep the OTP (until TTL) but count failed attempts.

3. **Resend & Attempt Control**

   * **Cooldown**: prevent `generateOtp` from being called more than once per `target` within, say, **30 seconds**.
   * **Max Attempts**: block verification after **5 failed attempts** in a rolling TTL window equal to `ttlSeconds`.
   * Expose `remainingAttempts(target): Int` that returns how many tries are left before lockout, and the seconds until reset.

> You can make the cooldown/attempt limits configurable via constructor params.

---

## Redis schema (suggested keys)

* `otp:{target}:code` → String (the OTP) with TTL = `ttlSeconds`
* `otp:{target}:cooldown` → String `"1"` with TTL = `cooldownSeconds` (existence blocks resend)
* `otp:{target}:failCount` → Int counter with TTL = remaining OTP TTL (reset alongside OTP)

> If you prefer fewer keys: embed metadata in a Hash. But strings keep it simple.

---

## Functional rules / acceptance criteria

* **TTL & overwrite**: generating a new OTP replaces the old one (new TTL).
* **One-time**: after a successful `verifyOtp`, the OTP is gone (cannot be used again).
* **Mismatch**: increments `failCount` (initialize to 0); when the count reaches `maxAttempts`, `verifyOtp` must **reject** further attempts until OTP TTL expiration.
* **Cooldown**: while `otp:{target}:cooldown` exists, `generateOtp` must refuse and return an error/exception (your choice) or a status value.
* **Race safety**: consume the OTP **atomically** on success (use `GETDEL` or a small Lua script).
* **Edge cases**:

  * Verifying with no active OTP → `false` and no counter change.
  * OTP expired → behaves like no active OTP.
  * New OTP resets fail counter and cooldown logic starts from generation time.

---

## Hints: Lettuce API to use

### Connections

```kotlin
val client = io.lettuce.core.RedisClient.create("redis://localhost:6379")
val connection = client.connect()
val cmds = connection.sync() // RedisCommands<String, String>
```

### Core commands

* Set with TTL (seconds): `cmds.setex(key, ttlSeconds.toLong(), value)`
  Or atomic set-if-absent with expire:

  ```kotlin
  cmds.set(key, "1", SetArgs().nx().ex(cooldownSeconds.toLong()))
  ```
* Get & delete atomically: **Redis ≥ 6.2** `cmds.getdel(key)`

  * If you must support older Redis, use a **Lua script** to “check + delete” atomically.
* TTL: `cmds.ttl(key)` (seconds), `cmds.pttl(key)` (ms)
* Increment counter: `cmds.incr(key)`; set TTL on first increment if needed:

  ```kotlin
  if (cmds.ttl(failKey) < 0) cmds.expire(failKey, remainingOtpTtl)
  ```

### Atomic consume with Lua (fallback to `GETDEL`)

```kotlin
val script = """
local key = KEYS[1]
local provided = ARGV[1]
local v = redis.call('GET', key)
if v and v == provided then
  redis.call('DEL', key)
  return 1
end
return 0
""".trimIndent()
// EVAL script 1 key value
val ok = cmds.eval<Int>(script, ScriptOutputType.INTEGER, arrayOf(otpKey), code)
```

### Cooldown set-if-absent

```kotlin
val setArgs = SetArgs().nx().ex(cooldownSeconds.toLong())
val res = cmds.set("otp:$target:cooldown", "1", setArgs) // returns "OK" or null
if (res == null) /* cooldown active */
```

---

## Suggested Kotlin interface (you implement)

```kotlin
class OtpService(
    private val cmds: RedisCommands<String, String>,
    private val ttlSeconds: Int = 180,
    private val cooldownSeconds: Int = 30,
    private val maxAttempts: Int = 5,
    private val codeLength: Int = 6
) {
    fun generateOtp(target: String): String
    fun verifyOtp(target: String, code: String): Boolean
    fun remainingAttempts(target: String): Pair<Int, Long> // (remaining, secondsUntilReset)
}
```

### Implementation notes

* **generateOtp**:

  * If cooldown key exists → reject. Use `SET NX EX` to enforce.
  * Generate code: zero-padded numeric string of `codeLength`.
  * `SETEX otp:{target}:code <ttl> <code>`
  * Reset fail counter: `DEL otp:{target}:failCount` (optional) or leave and let TTL expire.

* **verifyOtp**:

  * If `failCount >= maxAttempts` → reject immediately.
  * Use `GET` to check active OTP presence (and optionally TTL for aligning `failCount` TTL).
  * For match: **consume atomically** (`GETDEL` or Lua). Return true.
  * For mismatch: `INCR failCount` and if first increment, set `EXPIRE(failKey, remainingOtpTtl)` so it resets with the OTP.

* **remainingAttempts**:

  * `fail = GET failKey ?: 0`
  * `left = max(0, maxAttempts - fail)`
  * `resetSec = max(TTL(otpCodeKey), 0)`.

---

## Example flow (happy path)

1. `generateOtp("user@example.com")` → returns `"047219"`; keys set:

   * `otp:user@example.com:code = "047219"` (TTL 180s)
   * `otp:user@example.com:cooldown = "1"` (TTL 30s)
2. `verifyOtp("user@example.com", "047219")` → returns `true`; code key deleted.
3. Any further `verifyOtp(..., "047219")` → returns `false`.

## Example flow (failed attempts & lockout)

* 5 wrong tries → `failCount` reaches 5 → further `verifyOtp` calls return **locked** (you can return `false` or throw, but document behavior) until OTP TTL expires.

---

## What to submit

* **Kotlin class** implementing the interface above.
* **Unit tests (JUnit):**

  * Generates code and sets TTL (assert TTL > 0).
  * Cooldown prevents immediate resend.
  * Successful verify consumes code (second verify fails).
  * Mismatch increments fail count; lockout after N attempts; resets after OTP expiry.
  * Lua fallback path (if you simulate Redis < 6.2, optional).
* **README notes**:

  * Explain atomicity strategy (`GETDEL` vs Lua).
  * Document keys and expiry behavior.
  * Mention security caveats (never log OTPs in prod; use random secure PRNG).

---

## Bonus stretch goals (optional)

* **Sliding-window brute-force limiter** with a ZSET of attempt timestamps (`ZADD ts; ZREMRANGEBYSCORE` to keep last N seconds).
* **Per-IP throttling** alongside per-target.
* **Hash-based multi-channel OTP** (email + phone) under `otp:{target}`.

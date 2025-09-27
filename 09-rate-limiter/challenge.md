# ✅ Challenge: API Rate Limiter (Fixed Window + Sliding Window)

You’ll implement two strategies:

1. **Fixed Window** (fast, simple) — `max N requests per windowSeconds`
2. **Sliding Window (log via ZSET)** — rolling window using timestamps for smoother limits

Both return an **allow/deny** decision, remaining quota, and when the client can safely retry.

---

## API to implement

```kotlin
data class RateLimitDecision(
    val allowed: Boolean,
    val remaining: Int,        // remaining tokens in the current window
    val resetSeconds: Long,    // seconds until quota reset (or when it becomes < limit again)
    val reason: String? = null // e.g. "limit_exceeded"
)

interface RateLimiter {
    fun allowFixed(userId: String): RateLimitDecision
    fun allowSliding(userId: String): RateLimitDecision
}
```

Constructor parameters (suggested):

```kotlin
class RedisRateLimiter(
    private val cmds: RedisCommands<String, String>,
    private val limit: Int = 5,
    private val windowSeconds: Int = 60,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) : RateLimiter { ... }
```

---

## Redis schema

### Fixed Window (Strings)

* `rl:fixed:{userId}:{epochWindow}` → integer counter of requests in that fixed window

  * Set `EXPIRE` to `windowSeconds`

### Sliding Window (Sorted Set)

* `rl:slide:{userId}` → **ZSET** of request timestamps (score = millis, member = unique id)

---

## Functional requirements

### Common

* On request:

  * If **under limit** → allow, return remaining (limit - used - 1 after this request), with `resetSeconds`.
  * If **exceeds** → deny, `remaining = 0`, and `resetSeconds` = seconds until it’s permissible again.
* Your function **must** be **atomic** per user key (use Lua or MULTI).
* Time source: `clockMs()` (injectable for tests).

### Fixed Window specifics

* Window = `floor(now / windowSeconds)`
* Commands (atomic suggestion): `INCR` new key; on first create set `EXPIRE key windowSeconds`.
* `resetSeconds` = TTL of the key.

### Sliding Window specifics

* Keep only events in `(now - windowMs, now]` with `ZREMRANGEBYSCORE`.
* Add current event: `ZADD key now uniqMember`.
* Count current window: `ZCOUNT key (now-windowMs, now]`.
* If `count > limit`, **reject** (and **remove** the just-added member to keep accurate log).
* `resetSeconds`: rounded-up seconds until the **oldest** event in the window drops out:

  * Get `ZPOPMIN`? (don’t remove) → instead `ZRANGE key 0 0 WITHSCORES` to peek oldest;
    `resetMs = max(0, oldest + windowMs - now)`

All the above can be done **atomically** → use a **Lua script**.

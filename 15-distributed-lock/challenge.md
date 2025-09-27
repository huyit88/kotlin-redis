# Challenge: Distributed Lock (Single-node + Redlock Variant)

## Goal

Implement a **Redis-backed distributed lock** to coordinate access across multiple processes/instances.

---

## Part A: Single-node lock

* **Acquire**: `SET lock:{resource} {token} NX PX {ttl}`

  * `resource`: name of the lock (e.g., `"order:123"`)
  * `token`: random unique value (UUID) per client → prevents accidental unlock by others
  * `ttl`: expiration (ms) to avoid deadlocks if client crashes
* **Release**: only the owner (same token) can `DEL` the key. Use a **Lua script**:

  ```lua
  if redis.call("get", KEYS[1]) == ARGV[1] then
      return redis.call("del", KEYS[1])
  else
      return 0
  end
  ```

---

## Part B: Redlock variant (advanced)

* Use **multiple Redis instances** (usually 3 or 5).
* Acquire lock on **majority** (e.g., 3 of 5) with the same token and TTL.
* If successful within a time window, lock is considered held.
* Release = run the Lua release script on all nodes.
* Ensures stronger fault tolerance against single-node crashes or partitions.

---

## APIs to build

```kotlin
fun tryLock(resource: String, ttlMs: Long): String? 
// returns token if acquired, null otherwise

fun unlock(resource: String, token: String): Boolean
// releases lock if token matches
```

---

## Example Flow

1. Client A calls `tryLock("order:123", 5000)` → gets token `abc123`.
2. Client B tries same → fails (null).
3. Client A finishes work, calls `unlock("order:123", "abc123")`.
4. Client B can now acquire.
5. If A crashes, TTL auto-expires and lock is free again.

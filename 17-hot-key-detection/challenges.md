# Challenge: Hot Key Detection & Mitigation

## Goal

Detect “hot” keys in Redis (keys that are being accessed too frequently) and apply strategies to reduce load (e.g., local caching, request coalescing, or sharding).

---

## Requirements

1. **Track access counts**

   * Intercept reads/writes to your cache layer.
   * Increment a counter for each key: `INCR hotkey:{key}` with TTL (e.g. 60s).
   * This gives you per-minute access frequency.

2. **Detect hot keys**

   * If access count > threshold (e.g. >1000/min), mark the key as hot.
   * You can keep a `ZSET` ranking keys by frequency.

3. **Mitigation strategies**

   * For hot keys, avoid stampede by:

     * Serving from a local (in-process) cache with short TTL.
     * Or replicating value across multiple Redis keys (`hot:{key}:shard:1..N`) and load-balancing access.
     * Or request coalescing: only one thread refreshes, others wait.

---

## APIs to implement

```kotlin
fun recordAccess(key: String)
fun getHotKeys(topN: Int): List<Pair<String, Long>>  // key + count
fun isHot(key: String, threshold: Long): Boolean
```

---

## Example

* Threshold = 1000 requests/minute
* Simulate: `recordAccess("product:123")` 1200 times in 1 minute
* `isHot("product:123", 1000)` → true
* `getHotKeys(3)` → returns `[("product:123",1200), ("product:456",800), ("product:789",600)]`

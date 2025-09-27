## Challenge: **Cross-slot Ops Patterns (Cluster)**

### Goal

Implement safe, practical patterns to work with **keys spread across different hash slots** in Redis Cluster.

### What to build (Kotlin + Lettuce)

1. `clusterScan(pattern: String, countPerNode: Int): List<String>`

   * Iterate **all master nodes** and perform `SCAN` on each.
   * Return the union of keys matching `pattern` (order doesn’t matter).

2. `mgetCrossSlot(keys: List<String>): Map<String, String?>`

   * Support **MGET across multiple slots** by grouping keys per slot and issuing per-slot `MGET`, merging results in the **original order**.

3. `msetCrossSlot(pairs: Map<String, String>)`

   * Support **MSET across multiple slots** by grouping per slot and issuing per-slot `MSET`.

4. `setIfAllAbsent(keys: List<String>, ttlMs: Long): Boolean`

   * Cross-slot “all-or-nothing” **best-effort** lock: attempt `SET key value NX PX ttl` on **each key**.
   * If any `SET NX` fails, **roll back** the ones you set (delete them).
   * Return `true` only if all were absent and set successfully.

### Constraints

* Assume a **3-master+** Redis Cluster.
* **No hash tags**; keys intentionally span different slots.
* **No cross-slot Lua** (single node only).
* Keep network round trips low (batch/pipeline where possible).
* Be robust to partial failures (timeouts, some nodes down ➜ fail that operation).

### Example dataset

```
"user:u1:views"   -> "101"
"user:u2:views"   -> "7"
"user:u3:likes"   -> "3"
"order:1001:sum"  -> "2599"
"order:1002:sum"  -> "199"
```

### Example flows

* `clusterScan("user:*", 100)` → returns all `user:*` keys from **all masters**.
* `mgetCrossSlot(["user:u1:views","order:1002:sum","user:u3:likes"])`
  → `{"user:u1:views"="101","order:1002:sum"="199","user:u3:likes"="3"}`
* `msetCrossSlot({"user:u2:views"="9","order:1001:sum"="2600"})` → values updated.
* `setIfAllAbsent(["lock:report:2025-09","lock:export:42"], 5000)` → returns `true` if both absent; otherwise `false` and any provisional keys removed.

### Acceptance checks

* Works against a real **Cluster** (not standalone).
* `clusterScan` finds keys that live on different slots.
* `mgetCrossSlot/msetCrossSlot` succeed where naive multi-key ops would fail.
* `setIfAllAbsent` leaves **no partial locks** on failure.

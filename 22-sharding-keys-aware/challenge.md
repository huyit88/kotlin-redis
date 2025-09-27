## Challenge: **Sharding-Aware Keys & Pipelining (Cluster)**

### Goal

Design a tiny service that reads/writes many per-user counters efficiently on **Redis Cluster**, using **hash tags** to control key placement and **pipelining** to reduce round trips.

### APIs

* `incr(userId: String, metric: String, delta: Long = 1): Long`
* `get(userId: String, metric: String): Long`
* `mget(userId: String, metrics: List<String>): Map<String, Long>`
* `mset(userId: String, values: Map<String, Long>)`

### Requirements

* Use **key tag** to co-locate a user’s metrics: `metrics:{<userId>}:<metric>`.
* `mget/mset` must **pipeline** ops for multiple metrics (single connection), not loop with per-call RTT.
* Support at least 10k ops/sec on localhost (single thread) in a quick benchmark loop.
* All functions must be **idempotent** and safe under concurrency.
* Return `0` for missing counters.

### Example dataset

* Users: `u1`, `u2`
* Metrics per user: `views`, `likes`, `shares`
* Flow:

  1. `mset("u1", {"views":100, "likes":5, "shares":2})`
  2. `incr("u1","views",3)` → 103
  3. `mget("u1", ["views","likes","shares"])` → `{views=103, likes=5, shares=2}`
  4. `incr("u2","likes",10)` → 10

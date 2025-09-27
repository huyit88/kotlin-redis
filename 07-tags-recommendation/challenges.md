# ✅ Challenge: Tags & Recommendations (Jaccard)

## Goal

Implement a small Kotlin (Lettuce) library that:

1. Manages user tag sets in Redis, and
2. Returns the top-K most similar users to a given user using **Jaccard(A,B) = |A ∩ B| / |A ∪ B|**.

## Redis Schema

* **User tags set:** `user:{userId}:tags` (type: Set of strings)
  Examples of tags: `kotlin`, `redis`, `spring`, `docker`, `gaming`, …

### Required Operations

1. **addTags(userId, tags: Set<String>)**
   Add one or more tags to the user’s set.
2. **removeTags(userId, tags: Set<String>)**
   Remove one or more tags.
3. **getTags(userId): Set<String>**
   Fetch all tags for a user.
4. **similarUsers(userId, topK: Int, candidateUserIds: List<String>? = null): List<(otherUserId, similarity: Double)>**

   * Compute Jaccard similarity between `userId` and each candidate.
   * If `candidateUserIds` is null, consider **all** users (you may keep a global set `users:all` or accept a list in the API).
   * Return topK sorted by similarity desc, break ties by `otherUserId` ascending.
   * Exclude the `userId` itself.
   * If the base user has **0 tags**, return an empty list.

## Functional Requirements / Acceptance Criteria

* **Correctness**

  * Adding/removing tags updates Redis sets correctly.
  * Jaccard similarity uses exact formula:

    * `inter = |SINTER(user:{u}:tags, user:{v}:tags)|`
    * `union = |SUNION(user:{u}:tags, user:{v}:tags)|`
    * `similarity = inter / union` (double, 0 if union=0).
* **Performance**

  * Prefer **`SINTERCARD`** (Redis ≥ 7) for intersection cardinality when possible (fewer payloads).
  * Avoid `SMEMBERS` in a hot loop when you only need counts.
  * Use **pipelining** (Lettuce) for batch candidate comparisons.
* **Edge Cases**

  * If a user doesn’t exist → treat as empty set.
  * If both sets are empty → similarity = 0.
  * Duplicate tags in input are ignored by Redis Sets.

## Sample Dataset (for your manual tests)

```
U1: {kotlin, redis, spring, docker}
U2: {kotlin, redis, kubernetes}
U3: {python, data, redis}
U4: {gaming, docker, kotlin}
```

Expected pairwise Jaccard (rounded to 4 dp):

* J(U1,U2): inter={kotlin,redis}=2; union={kotlin,redis,spring,docker,kubernetes}=5 → 0.4
* J(U1,U3): inter={redis}=1; union size 6 → 0.1667
* J(U1,U4): inter={kotlin,docker}=2; union size 4 → 0.5  ← **highest**
* Top-2 similar to U1 → `[(U4, 0.5), (U2, 0.4)]`

---

# Hints: Lettuce API You’ll Likely Use

## Setup (Sync and Async—choose one style)

```kotlin
val client = io.lettuce.core.RedisClient.create("redis://localhost:6379")
val connection = client.connect() // StatefulRedisConnection<String, String>
val sync = connection.sync()      // RedisCommands<String, String>
// or:
// val async = connection.async()  // RedisAsyncCommands<String, String>
```

## Set Operations

* Add tags: `sync.sadd(key, *members)`
* Remove tags: `sync.srem(key, *members)`
* Get all: `sync.smembers(key)`
* Cardinality: `sync.scard(key)`
* Intersection members: `sync.sinter(key1, key2)` *(avoid for large sets if you just need counts)*
* **Intersection count (Redis 7+):** `sync.sintercard(numkeys, key1, key2, ...)`
* Union members: `sync.sunion(key1, key2)` *(again, avoid if you only need counts)*

### Union cardinality trick (no direct command):

Option A (simple, more bandwidth): `|SUNION| = sync.sunion(k1,k2).size`
Option B (fewer bytes via Lua; optional stretch): compute `|A ∪ B| = |A| + |B| - |A ∩ B|` using `SCARD` + `SINTERCARD`.

So Jaccard can be:

```
inter = SINTERCARD(A,B)
union = SCARD(A) + SCARD(B) - inter
similarity = inter / union
```

Lettuce calls:

```kotlin
val aSize = sync.scard(aKey)
val bSize = sync.scard(bKey)
val inter = sync.sintercard(2, aKey, bKey) // requires Redis 7+
val union = aSize + bSize - inter
val sim = if (union == 0L) 0.0 else inter.toDouble() / union.toDouble()
```

## Pipelining / Batching

Use **`RedisAsyncCommands`** and fire requests first, then `await`/`get()`:

```kotlin
val async = connection.async()
val futures = candidates.map { other ->
    val aSize = async.scard(aKey)
    val bSize = async.scard("user:$other:tags")
    val inter = async.sintercard(2, aKey, "user:$other:tags")
    Triple(other, aSize, bSize) to inter
}
// collect results & compute similarities
```

Or use `sync` with `MULTI` only if needed for atomic multi-key updates (not necessary for read-only similarity queries).

## Optional: Global User Registry

Maintain `users:all` to list candidates:

```kotlin
// on first user creation
sync.sadd("users:all", userId)
```

Then `sync.smembers("users:all")` to discover candidates (but prefer passing candidates from your app layer if the universe is large).

---

# Deliverables (what you’ll submit for review)

1. **Kotlin Implementation**

   * A class like `RedisTagService(redis: RedisCommands<String,String>)` with the four methods above.
2. **Unit/Integration Tests** (JUnit) covering:

   * Add/remove/get tags
   * Similarity on sample dataset (match expected numbers)
   * Edge cases: empty base user, user not found, identical sets, disjoint sets.
3. **README Notes**

   * Time/space complexity
   * Behavior when `SINTERCARD` is unavailable (fallback)
   * Any optimizations you implemented (pipelining, caching `SCARD`, etc).

---

# Stretch Goals (optional)

* **Top-N Similarity via Sorted Output**: store `(userId -> lastSimilarity)` temporarily in a Sorted Set `tmp:sim:{userId}` then `ZREVRANGE` top N (clean it afterward).
* **Weighted Jaccard** with tag weights using Hashes + Lua (advanced).
* **Namespace Isolation**: allow a `namespace` prefix for multi-tenant tests.

---

When you’re ready, implement it using Lettuce + Kotlin and share your code (or gist). I’ll assess correctness, complexity, edge cases, and style.
Say **OK** when you want to lock this challenge in and start coding, or ask for a minimal Kotlin scaffold to jump-start.

Awesome 🚀 Let’s push into the next Redis data structure:

# Challenge: Probabilistic Counting with **HyperLogLog**

## Goal

Use Redis **PFADD**, **PFCOUNT**, and **PFMERGE** to implement approximate unique counting (e.g., daily active users).

---

## Requirements

1. **Add event**

   ```kotlin
   fun addEvent(key: String, userId: String)
   ```

   * Add a user ID (or any identifier) to the HyperLogLog for that key (e.g., `"hll:2025-09-07"`).

2. **Get approximate unique count**

   ```kotlin
   fun count(key: String): Long
   ```

   * Return `PFCOUNT` for the key.

3. **Merge multiple keys**

   ```kotlin
   fun merge(intoKey: String, keys: List<String>)
   ```

   * Merge multiple HyperLogLogs into a destination key (`PFMERGE`).

---

## Example Dataset

* Day 1 (`hll:day1`) → add 1000 unique user IDs
* Day 2 (`hll:day2`) → add 1200 unique user IDs (200 overlap with day1)
* `count("hll:day1")` ≈ 1000
* `count("hll:day2")` ≈ 1200
* `merge("hll:week1", listOf("hll:day1","hll:day2"))`
* `count("hll:week1")` ≈ 2000 (approx, accounting for overlap)

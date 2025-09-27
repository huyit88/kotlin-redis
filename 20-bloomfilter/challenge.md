Perfect 👍

According to our roadmap, after **HyperLogLog**, the next **Advanced-level** challenge is:

---

# 🔮 Redis Advanced Level

## Challenge: **Bloom Filter** — Probabilistic Existence Checks

---

## Goal

Implement a **Bloom filter** using Redis bitmaps to quickly check if an element *might* exist (with false positives, but no false negatives).

---

## Requirements

1. **Add element**

   ```kotlin
   fun add(key: String, value: String)
   ```

   * Hash the value to multiple positions.
   * Set those bits in a Redis bitmap (`SETBIT`).

2. **Check existence**

   ```kotlin
   fun mightContain(key: String, value: String): Boolean
   ```

   * Hash the value to the same positions.
   * If all bits are set → return true (might exist).
   * If any bit is 0 → return false (definitely not).

3. **Parameters**

   * Bitmap size (e.g., 10,000 bits).
   * Number of hash functions (e.g., 3–5).

---

## Example Flow

* `add("bf:users", "alice")`
* `add("bf:users", "bob")`
* `mightContain("bf:users", "alice")` → true
* `mightContain("bf:users", "bob")` → true
* `mightContain("bf:users", "carol")` → false (or true, if unlucky false positive)

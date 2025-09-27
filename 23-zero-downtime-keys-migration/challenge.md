# 🧠 Redis Expert Level

## Challenge: **Zero-Downtime Key Migration**

---

### Goal

Design a migration pattern so you can **rename or restructure keys** (e.g., add new prefixes, split a namespace) **without downtime** or losing data.

---

### Requirements

1. **Dual-write strategy**

   * When writing new values, write both to the **old key** and the **new key format**.
   * Keeps data consistent during migration.

2. **Read with fallback**

   * `get(key)` should first try the new key format.
   * If not found, read from the old key.
   * Optionally backfill the new key if it only exists in old.

3. **Gradual cutover**

   * After a safe window (when all traffic is confirmed dual-written), drop the old keys.
   * Use `SCAN` + `DEL`/`UNLINK` to clean up.

---

### APIs to implement

```kotlin
fun setUserSession(userId: String, data: String)
fun getUserSession(userId: String): String?
fun cleanupOldSessions(batchSize: Int): Int   // delete in batches
```

* Old format: `session:<userId>`
* New format: `app:session:<userId>`
* Writes go to both.
* Reads prefer new.
* Cleanup deletes old.

---

### Example flow

1. `setUserSession("u123", "data1")` → writes to both keys.
2. `getUserSession("u123")` → reads `app:session:u123` first, else `session:u123`.
3. Run `cleanupOldSessions(100)` in background until old keys are gone.

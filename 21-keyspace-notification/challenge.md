# 🔔 Redis Advanced Level

## Challenge: **Keyspace Notifications for CDC (Change Data Capture)**

---

## Goal

Use Redis **keyspace notifications** (`__keyevent@*__:*`) to build a lightweight change-stream service — useful for cache invalidation, CDC pipelines, or event-driven apps.

---

## Requirements

1. **Enable notifications**

   * Redis config:

     ```
     CONFIG SET notify-keyspace-events AKEx
     ```

     (`A` = Alias for all event, `E` = keyevent events, `x` = expired events. Add `K` for keyspace, `g` for generic ops, etc.)

2. **Subscribe to events**

   ```kotlin
   fun subscribe(listener: (event: String, key: String) -> Unit)
   ```

   * Connect via Pub/Sub to `__keyevent@0__:*`.
   * Fire callback with event name (`expired`, `set`, `del`) and key name.

3. **Test flow**

   * Set a key with TTL: `SETEX foo 3 "bar"`.
   * Subscriber should print: `expired foo` after \~3s.
   * Similarly for `DEL` and `SET`.

---

## Example

* App subscribes to `__keyevent@0__:expired`.
* Run `SETEX session:42 2 "bob"`.
* After 2 seconds, listener prints:

  ```
  expired session:42
  ```

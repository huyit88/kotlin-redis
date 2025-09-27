## Challenge: **Streams Fan-Out (Multi-Groups, Idempotency, Backpressure)**

---

### 🎯 Goal

Build a system where **one producer stream** can **fan-out messages** to multiple **consumer groups**, while ensuring **no duplication**, **idempotent processing**, and some form of **backpressure control**.

---

### 🔑 Key Concepts

1. **Fan-out via consumer groups**

   * Same Redis stream → multiple groups.
   * Each group processes the full stream independently (like Kafka topics with multiple consumer groups).

2. **Idempotency**

   * Consumers may redeliver (e.g. after crash).
   * Each consumer should handle duplicates safely (e.g. dedup by message ID).

3. **Backpressure**

   * If one group lags behind, messages pile up in that group only.
   * Producer doesn’t need to wait.
   * But you may want to monitor lag (XINFO GROUPS).

---

### 🛠️ Requirements

* `publish(stream: String, event: Map<String,String>)`

  * Producer adds message to the stream.

* `createGroup(stream: String, group: String)`

  * Initializes a new consumer group.

* `read(stream: String, group: String, consumer: String, count: Int)`

  * Reads pending + new messages.
  * Uses `XREADGROUP` (like we did before).

* `ack(stream: String, group: String, id: String)`

  * Acknowledge processed message.

* `lag(stream: String, group: String): Long`

  * Returns number of messages still pending for that group (via `XINFO GROUPS`).

---

### 📊 Example Flow

1. Producer:

   ```kotlin
   publish("orders", mapOf("orderId" to "o123", "status" to "NEW"))
   ```

2. Two independent groups consume:

   * `"analytics"` group logs stats.
   * `"billing"` group charges payment.

3. If analytics consumer crashes, billing continues normally.

4. When analytics comes back, it reclaims pending messages via `XAUTOCLAIM`.

5. Monitoring shows `"analytics"` group lagging:

   ```
   lag("orders","analytics") = 120
   ```

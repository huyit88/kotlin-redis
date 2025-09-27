# Challenge: Streams — Event Log + Consumer Groups

## Goal

Build an event pipeline using Redis **Streams** with **Consumer Groups** for reliable processing.

## Implement

* `publish(stream, eventJson)` → append event.
* `createGroup(stream, group)` → create if not exists.
* `readAndClaim(stream, group, consumer, count, blockMs)` → read pending/new entries for this consumer.
* `ack(stream, group, messageId)` → acknowledge.
* `retryStuck(stream, group, minIdleMs, limit)` → claim messages idle > `minIdleMs` to this consumer.
* `pendingCount(stream, group)` → total pending messages.

## Requirements

* Use a single stream (e.g., `orders:events`).
* Use one group (e.g., `orders:workers`) with multiple consumers.
* `readAndClaim` should:

  * First try **pending** (XPENDING → XCLAIM/XAUTOCLAIM), then **new** (XREADGROUP).
  * Return message id + payload.
* `ack` must remove from PEL.
* `retryStuck` reassigns long-idle messages.
* Idempotency: processing a message twice must be safe (simulate with a processed-id Set/Hash per consumer).
* Durable: no message loss; unacked stay pending.

## Example dataset

Stream: `orders:events`
Events (JSON):

1. `{"type":"order_created","id":101}`
2. `{"type":"order_paid","id":101}`
3. `{"type":"order_created","id":102}`

### Example flow

* `createGroup("orders:events","orders:workers")`
* `publish` 1–3.
* Consumer A `readAndClaim(..., count=2)` → gets #1, #2.
* Consumer A acks #1; crashes before #2.
* Consumer B `retryStuck(..., minIdleMs=5000)` → claims #2.
* Consumer B processes and acks #2; later reads new messages normally.

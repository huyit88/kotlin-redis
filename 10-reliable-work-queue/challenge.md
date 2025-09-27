# Challenge: Reliable Work Queue

## Goal

Build a Redis-backed reliable queue with:

* **Producer**: enqueue jobs.
* **Consumer**: fetch jobs for processing with a **visibility timeout**.
* **Retry**: if not acknowledged before timeout, job becomes available again.
* **Ack**: mark job done.
* **Dead-letter**: after max retries, move job to DLQ.

## Requirements

* **APIs** (suggested names; define your own types):

  * `enqueue(queue, jobPayload)`
  * `reserve(queue): ReservedJob?` → returns a job “in flight”
  * `ack(queue, jobId)` → completes a reserved job
  * `retryCount(queue, jobId): Int`
  * `pending(queue): Long` (ready jobs)
  * `inflight(queue): Long`
  * `deadLetter(queue): Long`
* **Visibility timeout** (e.g., 30s): if a reserved job isn’t acked within this window, it must reappear for reservation.
* **Max retries** (e.g., 5): on exceeding, move to DLQ.
* **Idempotent enqueue** (optional): ignore duplicates if `jobId` already exists and isn’t completed.
* **Ordering**: approximate FIFO is acceptable.

## Acceptance Criteria

* Enqueued jobs become **pending**.
* `reserve` moves one job to **in-flight**, returns it with a unique `jobId`.
* `ack` removes it from the system (not counted in any queue).
* If not acked before timeout, it reappears in **pending** and `retryCount` increases.
* After exceeding max retries, job is in **DLQ** and no longer reservable.
* Concurrency: multiple consumers can reserve distinct jobs without conflicts.

## Example Dataset (for testing)

* Queue: `email`
* Jobs (payloads):

  1. `{"to":"a@x.com","subj":"Hi A"}`
  2. `{"to":"b@x.com","subj":"Hi B"}`
  3. `{"to":"c@x.com","subj":"Hi C"}`

### Example Flow

1. Enqueue 1–3 → `pending(email)=3`.
2. Consumer reserves job 1 → `inflight=1, pending=2`.
3. Do not ack; wait past visibility timeout → job 1 becomes pending again; `retryCount(job1)=1`.
4. Repeat until `retryCount > max`, then job 1 is in DLQ; cannot be reserved.
5. Other jobs can be reserved/acked normally.


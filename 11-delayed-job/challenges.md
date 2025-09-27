# Challenge: Delayed Jobs with ZSET

## Goal

Build a scheduler where jobs are enqueued to run **in the future** and workers claim only **due** jobs.

## API (you can name differently)

* `schedule(queue, jobPayload, runAtEpochMs, jobId?) : String`
* `claimDue(queue, limit: Int): List<ReservedJob>`  // returns up to `limit` due jobs and marks them “inflight”
* `ack(queue, jobId)`                                // marks completed
* `pendingCount(queue): Int`                         // scheduled (not yet due)
* `inflightCount(queue): Int`

## Requirements

* Store jobs with a **ZSET** scored by `runAtEpochMs` (due time).
* `claimDue`:

  * Fetch jobs with score `<= now`.
  * Move each claimed job to an **inflight** structure with a visibility timeout (e.g., 60s).
  * Return their payloads/ids.
* If not acked before visibility timeout, the job must become claimable again (or be reinserted into the due ZSET).
* Idempotent `schedule` when a `jobId` is provided (don’t duplicate).
* At-least-once delivery is acceptable; ensure no job is lost.
* Keep approximate FIFO for equal due times.

## Example dataset

Queue: `reminders`
Jobs:

1. `{ "msg": "Drink water" }` at `now + 5_000`
2. `{ "msg": "Stand up" }` at `now + 10_000`
3. `{ "msg": "Meeting" }` at `now + 10_000`

### Example flow

* `schedule` 1–3 → `pendingCount(reminders)=3`.
* Immediately `claimDue(reminders, 10)` → returns `[]`.
* After 5s, `claimDue(..., 10)` → returns job 1; `inflightCount=1`.
* Don’t ack; after visibility timeout, job 1 becomes claimable again.
* After 10s total, `claimDue(..., 10)` → returns jobs 2 & 3 (and 1 if previously timed out).

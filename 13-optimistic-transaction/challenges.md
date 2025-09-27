# Challenge: Optimistic Transactions (WATCH/MULTI/EXEC)

## Goal

Use Redis `WATCH` + `MULTI/EXEC` to implement an **atomic wallet transfer** between two users.

## APIs (you can choose names)

* `deposit(userId: String, amount: Int)`
* `balance(userId: String): Int`
* `transfer(fromUser: String, toUser: String, amount: Int): Boolean`

## Requirements

* **Balance stored in Redis** (e.g., key = `wallet:{userId}` as an integer).
* `deposit` = `INCRBY`.
* `balance` = `GET` and parse as int.
* `transfer`:

  * Optimistic locking: `WATCH wallet:from wallet:to`.
  * Check `from` balance ≥ amount.
  * If ok, `MULTI`, then `DECRBY wallet:from`, `INCRBY wallet:to`, then `EXEC`.
  * If `EXEC` fails (because another client modified watched keys), retry a few times (e.g., 3).
  * Return `true` if success, `false` otherwise.

## Acceptance Criteria

* If `fromUser` has enough balance, transfer succeeds atomically.
* If insufficient funds, transfer aborts and returns false.
* Concurrent transfers still keep balances consistent (no overdraft).
* Retry logic works when conflicts happen.

---

Example dataset:

```
wallet:alice = 100
wallet:bob   = 50
```

* `transfer("alice","bob",30)` → alice=70, bob=80.
* `transfer("alice","bob",200)` → returns false, balances unchanged.

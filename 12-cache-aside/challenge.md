# Challenge: Cache-Aside with Stampede Protection

## Goal

Build a Redis-backed cache-aside layer that prevents thundering herds when data is cold or expired.

## APIs (name them as you like)

* `get(key, loader: () -> String): String`
* `set(key, value: String, ttlSeconds: Int)`
* `invalidate(key)`

## Requirements

* **Cache-aside**: on `get`, if cache miss → call `loader`, store result with TTL, return value.
* **Stampede protection**: when many callers request the same cold/expired key, only one hits `loader`; others wait or serve stale.

  * Implement either **mutex** or **stale-while-revalidate** (serve stale for `staleTtl`, refresh in background/foreground).
* **Negative caching**: cache “not found” with short TTL to avoid repeated misses.
* **TTL/Expiration**: configurable TTLs; store value + metadata (e.g., `expiresAt`, `staleUntil`).
* **Invalidate**: immediately removes or versions-out the key.
* **Idempotent set**: `set` should overwrite existing value and metadata consistently.

## Acceptance Criteria

* Single cold request triggers at most one `loader` call under high concurrency.
* After TTL expiry, first request refreshes; others don’t stampede.
* Negative result is cached and suppresses repeated loads within its TTL.
* `invalidate` forces next `get` to call `loader`.
* Works for multiple keys independently.

## Example dataset

Pretend DB table `products`:

* `p:1 → {"id":1,"name":"Keyboard"}`
* `p:2 → {"id":2,"name":"Mouse"}`
* `p:404 → (missing)` → should be negative-cached briefly.

## Example flows

1. Cold `get("p:1")` → loader called once, value cached with TTL.
2. Many concurrent `get("p:1")` right after expiry → no stampede; one refresh, others served stale or block briefly.
3. `get("p:404")` → caches miss marker; subsequent calls within short TTL don’t hit loader.
4. `invalidate("p:1")` → next `get` reloads from loader.

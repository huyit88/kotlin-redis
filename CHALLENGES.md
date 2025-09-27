Redis Basic Level
│
├── 1. Data structures 101
│ ├── ✅ Strings & counters → OTP service
│ ├── ✅ Strings & counters → Simple account balance & transfer
│ ├── ✅ Sets → Tagging system + Jaccard similarity
│ ├── ✅ Lists → Fixed/sliding window rate limiter
│
└── 2. Simple caching patterns
    ├── ✅ Cache-aside with stampede protection
    └── ✅ Cache invalidate / negative caching

Redis Intermediate Level

│
├── 3. Reliable task processing
│ ├── ✅ Reliable work queue (reserve, ack, retry, dead-letter)
│ ├── ✅ Delayed jobs with ZSET (schedule + claim due)
│
├── 4. Transactions & consistency
│ ├── ✅ Optimistic transactions (WATCH/MULTI/EXEC)
│ ├── ✅ Pessimistic locks with SET NX (basic lock)
│
└── 5. Analytics with Sorted Sets
    ├── ✅ Leaderboard (record, rank, topN, around)

Redis Advanced Level

│
├── 6. Streams & real-time data
│ ├── ✅ Stream producer + consumer groups
│ ├── ✅ Pending messages & auto-claim (XAUTOCLAIM)
│ ├── ✅ Streams fan-out (multi-groups, idempotency, backpressure)
│
├── 7. Distributed locks
│ ├── ✅ Single-node lock (SET NX PX + Lua unlock)
│ ├── ✅ Redlock (multi-node consensus)
│ ├── ✅ Watchdog / auto-renewal
│
├── 8. Hot key detection & mitigation
│ ├── ✅ Access counters + leaderboard of hot keys
│ ├── ✅ Mitigation (local cache, request coalescing, sharding)
│
└── 9. Probabilistic data structures
    ├── ✅ HyperLogLog (PFADD/PFCOUNT/PFMERGE)
    ├── ✅ Bloom filter with bitmaps + hashes
    └── 🟦 Cuckoo filter (optional advanced exercise)

Redis Expert Level
│
├── 10. Zero-downtime migration
│ ├── ✅ Dual-write (old + new keys)
│ ├── ✅ Read fallback + backfill
│ ├── ✅ Cleanup with SCAN + UNLINK
│
├── 11. Scaling & clustering
│ ├── ✅ Sharding-aware keys with hash tags
│ ├── ✅ MGET/MSET pipelining
│ ├── ✅ Cross-slot ops patterns (e.g. SCAN across slots, Lua)
│
├── 12. Advanced consistency & CRDTs
│ ├── ✅ PN-Counter (merge by max per field)
│ ├── ✅ OR-Set (distributed sets with add/remove wins)
│ ├── 🟦 G-Counter (grow-only counter)
│ ├── 🟦 Multi-value registers (last-write-wins)
│
├── 13. Keyspace notifications & CDC
│ ├── ✅ Learned flashcards (what/why/how)
│ ├── ✅ Implement a CDC listener (subscribe to __keyevent@0__:*)
│
├── 14. Low-level protocol & performance profiling
│ ├── 🟦 RESP basics (serialization format)
│ ├── 🟦 Pipelining internals & benchmarking
│ ├── 🟦 Profiling memory/CPU/latency (MONITOR, SLOWLOG, LATENCY)
│ ├── 🟦 Using redis-benchmark & perf tools
│
└── 15. Observability & SLOs
    ├── 🟦 Hot key dashboards
    ├── 🟦 Tail latency reduction (hedged reads)
    └── 🟦 Slowlog analysis & tuning
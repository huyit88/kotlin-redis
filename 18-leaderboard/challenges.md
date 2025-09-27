# Challenge: Leaderboard with Sorted Sets

## Goal

Use Redis **ZSET** to implement a game leaderboard that supports adding/updating scores, fetching top players, rank queries, and surrounding ranks.

---

## Requirements

1. **Add/update score**

   * `recordScore(playerId: String, score: Double)`
   * If player already exists, update their score.

2. **Get top N**

   * `topN(n: Int): List<Pair<String, Double>>`
   * Highest scores first.

3. **Get rank**

   * `rank(playerId: String): Long?`
   * Return player’s current rank (1-based).

4. **Get around player**

   * `around(playerId: String, radius: Int): List<Pair<String, Double>>`
   * Return player + `radius` players above and below.

---

## Example

Dataset:

```
Alice: 1200
Bob:   800
Cara:  1500
Dave:  900
```

* `topN(3)` → `[("Cara",1500),("Alice",1200),("Dave",900)]`
* `rank("Alice")` → `2`
* `around("Alice",1)` → `[("Cara",1500),("Alice",1200),("Dave",900)]`

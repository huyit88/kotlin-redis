## Challenge: **OR-Set (Observed-Removed Set) CRDT**

---

### 🎯 Goal

Build a distributed **set** that supports **add** and **remove** operations across replicas, ensuring convergence without conflicts.

---

### 🔑 How OR-Set works

* **Naïve sets** are ambiguous: if one replica adds `X` and another removes `X`, which wins?
* **OR-Set** solves this by giving each **add** a unique **tag** (e.g. UUID or timestamp).
* A remove deletes only the *observed tags* it has seen.
* When replicas merge, they union tags and removals → final state is consistent.

---

### 🛠️ Requirements

Implement a `CrdtORSet` with:

```kotlin
fun add(key: String, element: String)
fun remove(key: String, element: String)
fun contains(key: String, element: String): Boolean
fun members(key: String): Set<String>
fun mergeFromRemote(key: String, remote: RedisCommands<String,String>)
```

* Store adds in a **Redis Hash**:

  * `orset:<key>:adds` → field = `element:tag`, value = element
* Store removals in a **Redis Set**:

  * `orset:<key>:removes` → entries are `element:tag`
* **add**: generate a UUID tag, `HSET adds element:tag element`
* **remove**: copy all current tags for `element` from `adds` → into `removes`
* **contains**: element is in set if it has **at least one tag in `adds` not in `removes`**
* **members**: union all surviving elements
* **mergeFromRemote**: pull remote `adds`/`removes` and update local by **set union**.

---

### 📊 Example flow

Replica A:

```text
add("fruits","apple")   → adds {apple:uuid1}
```

Replica B:

```text
add("fruits","apple")   → adds {apple:uuid2}
remove("fruits","apple")→ removes {apple:uuid2}
```

Merge:

* adds = {apple\:uuid1, apple\:uuid2}
* removes = {apple\:uuid2}
* surviving tags = {apple\:uuid1}
* ✅ apple is still present (remove only killed its observed tag).

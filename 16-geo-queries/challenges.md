# Challenge: Geo Queries — Store Locator

## Goal

Use Redis **GEO** commands to implement a “find nearby” feature (like locating stores, drivers, or delivery points).

---

## APIs to implement

* `addLocation(id: String, lat: Double, lon: Double)`

  * Add/update an entity’s geolocation.
* `nearby(lat: Double, lon: Double, radiusKm: Double, limit: Int): List<Location>`

  * Find the nearest `limit` entities within `radiusKm` around the given point.
* `distance(id1: String, id2: String): Double`

  * Get distance (in km) between two entities.

---

## Requirements

* Use a single Redis key for your set of locations, e.g. `"geo:stores"`.
* Internally use:

  * `GEOADD` for adding/updating locations.
  * `GEORADIUS` or `GEOSEARCH` for nearby search (depending on Redis version).
  * `GEODIST` for distance queries.
* Return results as a Kotlin data class:

  ```kotlin
  data class Location(val id: String, val lat: Double, val lon: Double, val distKm: Double? = null)
  ```
* Ensure that `nearby` is sorted by distance ascending.
* Cap results to `limit`.

---

## Example Dataset

Add three stores:

* `"store:1"` → (37.7749, -122.4194)  // San Francisco
* `"store:2"` → (34.0522, -118.2437)  // Los Angeles
* `"store:3"` → (40.7128, -74.0060)   // New York

Example flows:

* `nearby(37.77, -122.42, 500, 2)` → finds SF and LA (within 500 km).
* `distance("store:1","store:2")` → \~559 km.

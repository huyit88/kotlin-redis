import com.example.shared.RedisHelper
import io.lettuce.core.KeyValue

fun main() {
    println("Running Lettuce cluster test...")

    RedisHelper.withRedisCluster { commands ->
        // 1) Basic SET/GET on the cluster (will redirect to correct node)
        val basicKey = "test:cluster:key"
        val basicValue = "hello-cluster"
        val setResult = commands.set(basicKey, basicValue)
        val getResult = commands.get(basicKey)
        println("SET $basicKey -> $setResult, GET -> $getResult")

        // 2) Hash tag co-location demo: all keys with {u1} go to the same slot
        val coLocated = mapOf(
            "user:{u1}:name" to "Alice",
            "user:{u1}:age" to "25",
            "user:{u1}:city" to "NYC"
        )
        val msetResult = commands.mset(coLocated)
        println("MSET user:{u1}:* -> $msetResult")

        val keys = arrayOf("user:{u1}:name", "user:{u1}:age", "user:{u1}:city")
        val mgetResults: List<KeyValue<String, String>> = commands.mget(*keys)
        mgetResults.forEach { kv ->
            val value = if (kv.hasValue()) kv.value else "<nil>"
            println("MGET ${kv.key} -> $value")
        }

        // 3) Cluster info and keyslot checks
        val info = commands.clusterInfo()
        println("cluster_state=${info.toString()}")

        val slotName = commands.clusterKeyslot("user:{u1}:name")
        val slotAge = commands.clusterKeyslot("user:{u1}:age")
        val slotCity = commands.clusterKeyslot("user:{u1}:city")
        println("keyslots: name=$slotName age=$slotAge city=$slotCity (should be identical)")

        "" // return value to satisfy block type; not used
    }

    println("Done.")
}
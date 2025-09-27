import com.example.shared.RedisHelper
import io.lettuce.core.cluster.api.sync.RedisAdvancedClusterCommands
import io.lettuce.core.api.sync.RedisCommands
import kotlin.system.measureTimeMillis

fun main(){    
    println("Testing single-node connection to cluster node...")
    RedisHelper.withRedisSingle(){cmds->
        cmds.flushall()
        println("✅ Single-node connection works!")
        cmds.set("test", "success")
        println("✅ Set operation works!")
        val result = cmds.get("test")
        println("✅ Get operation works: $result")
    }
    
    println("\nTesting cluster connection...")
    try {
        RedisHelper.withRedisCluster(){cmds->
            cmds.flushall()
            println("✅ Cluster connection works!")

            val um = UserMetrics(cmds)
            um.incr("u1", "views", 1L)
            println("✅ Cluster operations work!")
        }
    } catch (e: Exception) {
        println("❌ Cluster connection failed: ${e.message}")
        e.printStackTrace()
    }
}

class UserMetrics(private val cmds: RedisAdvancedClusterCommands<String, String>) {

    private fun key(u: String, m: String) = "metrics:{${u}}:${m}"

    fun incr(userId: String, metric: String, delta: Long = 1): Long {
        val k = key(userId, metric)
        return cmds.incrby(k, delta)
    }

    fun get(userId: String, metric: String): Long {
        val k = key(userId, metric)
        return cmds.get(k)?.toLongOrNull() ?: 0L
    }

    fun mget(userId: String, metrics: List<String>): Map<String, Long> {
        val keys = metrics.map { key(userId, it) }
        val kvs = cmds.mget(*keys.toTypedArray())

        // Map results back to metric names; MGET preserves order
        return metrics.zip(kvs).associate { (metric, kv) ->
            metric to (if (kv.hasValue()) kv.value.toLongOrNull() ?: 0L else 0L)
        }
    }

    fun mset(userId: String, values: Map<String, Long>) {
        val full: Map<String, String> = values.entries.associate { (metric, v) ->
            key(userId, metric) to v.toString()
        }
        cmds.mset(full) // single round-trip within the same slot thanks to hash tags
    }
}
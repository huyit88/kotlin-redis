import io.lettuce.core.api.sync.RedisCommands
import io.lettuce.core.ScriptOutputType
import io.lettuce.core.SetArgs
import io.lettuce.core.ScanArgs
import io.lettuce.core.ScanCursor
import io.lettuce.core.KeyScanCursor
import io.lettuce.core.cluster.api.StatefulRedisClusterConnection
import io.lettuce.core.cluster.SlotHash
import io.lettuce.core.models.role.RedisInstance
import com.example.shared.RedisHelper

fun main() {
    val clusterClient = RedisHelper.getClusterClient()               // your helper
    val clusterConn: StatefulRedisClusterConnection<String, String> = clusterClient.connect()
    try {
        val ops = CrossSlotOps(clusterConn)
        val sync = clusterConn.sync()

        ops.msetCrossSlot(
            mapOf(
                "user:u1:views" to "101",
                "user:u2:views" to "7",
                "user:u3:likes" to "3",
                "order:1001:sum" to "2599",
                "order:1002:sum" to "199"
            )
        )

        val userKeys = ops.clusterScan("user:*", countPerNode = 100)
        println("clusterScan user:*  -> $userKeys")

        val multi = ops.mgetCrossSlot(listOf("user:u1:views", "order:1002:sum", "user:u3:likes", "missing:key"))
        println("mgetCrossSlot       -> $multi")

        ops.msetCrossSlot(mapOf("user:u2:views" to "9", "order:1001:sum" to "2600"))
        val afterUpdate = ops.mgetCrossSlot(listOf("user:u2:views", "order:1001:sum"))
        println("after msetCrossSlot -> $afterUpdate")

        val lockKeys = listOf("lock:report:2025-09", "lock:export:42")
        val ok1 = ops.setIfAllAbsent(lockKeys, ttlMs = 5_000)
        println("setIfAllAbsent (1)  -> $ok1") 
        val ok2 = ops.setIfAllAbsent(lockKeys, ttlMs = 5_000)
        println("setIfAllAbsent (2)  -> $ok2")

        sync.del(*lockKeys.toTypedArray())
    } finally {
        clusterConn.close()
        clusterClient.shutdown()
    }
}

class CrossSlotOps(
    private val cluster: StatefulRedisClusterConnection<String,String>
){
    fun clusterScan(pattern: String, countPerNode: Int): List<String>{
        val list = mutableListOf<String>()
        var scanCursor = ScanCursor.INITIAL

        val masters = cluster.partitions.partitions.filter{it.role == RedisInstance.Role.MASTER && it.isConnected}
        for(p in masters){
            val nodeSync = cluster.getConnection(p.nodeId).sync()
            val scanArgs = ScanArgs.Builder.matches(pattern).limit(countPerNode.toLong())
            do{
                val scan = nodeSync.scan(scanCursor, scanArgs)
                list += scan.keys
                scanCursor = scan
            }while( !scan.isFinished)
        }
        
        return list.distinct()
    }

    fun mgetCrossSlot(keys: List<String>): Map<String, String?>{
        if(keys.isEmpty()) return emptyMap<String,String?>()
        val kvs = cluster.sync().mget(*keys.toTypedArray())
        return keys.zip(kvs).associate{(k,kv)-> k to if(kv.hasValue()) kv.value else null}
    }

    fun msetCrossSlot(pairs: Map<String, String>){
        if(pairs.isNotEmpty()) cluster.sync().mset(pairs)
    }

    fun setIfAllAbsent(keys: List<String>, ttlMs: Long): Boolean {
        if (keys.isEmpty()) return true

        val setArgs = SetArgs().nx().px(ttlMs) // ttlMs is already Long
        val token = java.util.UUID.randomUUID().toString()
        val acquiredByNode = mutableMapOf<String, MutableList<String>>()

        return try {
            val bySlot = keys.groupBy { SlotHash.getSlot(it) }
            for ((slot, group) in bySlot) {
                val part = cluster.partitions.getPartitionBySlot(slot) ?: error("No partition for slot $slot")
                val sync = cluster.getConnection(part.nodeId).sync()
                for (k in group) {
                    val res = sync.set(k, token, setArgs)
                    if (res == "OK") {
                        acquiredByNode.computeIfAbsent(part.nodeId) { mutableListOf() }.add(k)
                    } else {
                        rollback(acquiredByNode, token)
                        return false
                    }
                }
            }
            true
        } catch (t: Throwable) {
            rollback(acquiredByNode, token)
            false
        }
    }

    private fun rollback(acquiredByNode: Map<String, List<String>>, token: String) {
        if (acquiredByNode.isEmpty()) return
        val script = """
            if redis.call('GET', KEYS[1]) == ARGV[1] then
                return redis.call('DEL', KEYS[1])
            else
                return 0
            end
        """.trimIndent()
        for ((nodeId, keys) in acquiredByNode) {
            val sync = cluster.getConnection(nodeId).sync()
            for (k in keys) {
                // compare-and-delete so we don’t remove someone else’s later lock
                sync.eval<Long>(script, ScriptOutputType.INTEGER, arrayOf(k), token)
            }
        }
    }
}
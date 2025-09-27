package com.example.shared

import io.lettuce.core.RedisClient
import io.lettuce.core.resource.ClientResources
import io.lettuce.core.RedisURI
import io.lettuce.core.api.sync.RedisCommands
import io.lettuce.core.api.async.RedisAsyncCommands
import io.lettuce.core.cluster.RedisClusterClient
import io.lettuce.core.cluster.api.sync.RedisAdvancedClusterCommands
import io.lettuce.core.cluster.api.StatefulRedisClusterConnection
import io.lettuce.core.cluster.models.partitions.RedisClusterNode
import io.lettuce.core.models.role.RedisInstance

object RedisConfig {
    const val CONN = "redis://localhost:6379/0"
    const val CONN1 = "redis://localhost:6379/0"
    const val CONN2 = "redis://localhost:6380/0"
}

object RedisHelper {
    private fun clusterSeedsFromEnv(): List<RedisURI> {
        val seedsEnv = System.getenv("REDIS_CLUSTER_SEEDS")
        if (!seedsEnv.isNullOrBlank()) {
            return seedsEnv.split(',')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .map { seed ->
                    val uri = if (seed.startsWith("redis://")) seed else "redis://$seed"
                    RedisURI.create(uri)
                }
        }
        // Fallback to localhost for host execution
        return listOf(
            RedisURI.create("redis://localhost:7001"),
            RedisURI.create("redis://localhost:7002"),
            RedisURI.create("redis://localhost:7003"),
            RedisURI.create("redis://localhost:7004"),
            RedisURI.create("redis://localhost:7005"),
            RedisURI.create("redis://localhost:7006")
        )
    }

    fun getMasterNodes(cluster: StatefulRedisClusterConnection<String,String>):List<RedisClusterNode>{
        return cluster
                .partitions
                .partitions
                .filter{it.role == RedisInstance.Role.MASTER && it.isConnected}
    }
    
    fun <T> withRedis(block: (RedisCommands<String, String>) -> T): T {
        RedisClient.create(RedisConfig.CONN).use { client ->
            client.connect().use { conn ->
                val cmds = conn.sync()
                return block(cmds)
            }
        }
    }

    fun getClusterClient(): RedisClusterClient{
        // Determine cluster seeds from environment or fallback to localhost ports
        val clusterNodes = clusterSeedsFromEnv()
        
        val clusterClient = RedisClusterClient.create(clusterNodes)
        
        // Configure cluster client for Docker environment - completely disable topology discovery
        clusterClient.setOptions(
            io.lettuce.core.cluster.ClusterClientOptions.builder()
                .topologyRefreshOptions(
                    io.lettuce.core.cluster.ClusterTopologyRefreshOptions.builder()
                        // Completely disable topology refresh
                        .enablePeriodicRefresh(false)
                        .closeStaleConnections(false)
                        .dynamicRefreshSources(false)
                        .build()
                )
                .socketOptions(
                    io.lettuce.core.SocketOptions.builder()
                        .connectTimeout(java.time.Duration.ofSeconds(10))
                        .build()
                )
                .autoReconnect(true) // Enable auto-reconnect but with limited topology discovery
                .validateClusterNodeMembership(false) // Important for Docker environments
                .maxRedirects(3) // Limit redirects
                .build()
        )
        return clusterClient
    }

    fun <T> withRedisCluster(block: (RedisAdvancedClusterCommands<String, String>) -> T): T {
        getClusterClient().use { client ->
            client.connect().use { conn ->
                val cmds = conn.sync()
                return block(cmds)
            }
        }
    }
    
    // Alternative: Simple single-node Redis for testing
    fun <T> withRedisSingle(block: (RedisCommands<String, String>) -> T): T {
        RedisClient.create(RedisConfig.CONN).use { client ->
            client.connect().use { conn ->
                val cmds = conn.sync()
                return block(cmds)
            }
        }
    }
    



    suspend fun <T> withRedisSuspend(block: suspend (RedisAsyncCommands<String, String>) -> T): T {
        val client = RedisClient.create(RedisConfig.CONN)
        client.connect().use { connection ->
            val cmds = connection.async()
            return block(cmds)
        }
    }
}


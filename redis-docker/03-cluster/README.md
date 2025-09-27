# Redis Cluster Setup for Learning

This directory contains a complete Redis Cluster setup with 6 nodes (3 masters + 3 replicas) for learning and development purposes.

## 🏗️ Architecture

```
Master Nodes:          Replica Nodes:
├── Node 1 (7001) ──── Node 4 (7004)
├── Node 2 (7002) ──── Node 5 (7005)  
└── Node 3 (7003) ──── Node 6 (7006)
```

- **Hash Slots**: 16384 slots distributed across 3 masters
- **Replication**: Each master has 1 replica for high availability
- **Ports**: 7001-7006 for client connections, 17001-17006 for cluster bus

## 🚀 Quick Start

### 1. Start the Cluster
```bash
# Method 1: Using the convenience script
chmod +x start-cluster.sh
./start-cluster.sh

# Method 2: Using docker-compose directly
docker-compose up -d
```

### 2. Test the Cluster
```bash
# Run automated tests
chmod +x test-cluster.sh
./test-cluster.sh

# Or connect manually
docker exec -it redis-cluster-1 redis-cli -c -p 7001
```

### 3. Stop the Cluster
```bash
# Using the convenience script
chmod +x stop-cluster.sh
./stop-cluster.sh

# Or using docker-compose
docker-compose down -v
```

## 🧪 Learning Examples

### Basic Cluster Operations
```bash
# Connect to any node (cluster mode)
redis-cli -c -h localhost -p 7001

# Set a key (will be automatically redirected to correct node)
SET mykey "Hello Cluster"

# Get the key from any node
GET mykey
```

### Hash Tags for Co-location
```bash
# Keys with same hash tag go to same slot
SET user:{u1}:name "Alice"
SET user:{u1}:age "25" 
SET user:{u1}:city "NYC"

# All these keys are on the same node, enabling efficient MGET
MGET user:{u1}:name user:{u1}:age user:{u1}:city
```

### Cluster Information
```bash
# View cluster status
CLUSTER INFO

# View all nodes
CLUSTER NODES

# Find which slot a key belongs to
CLUSTER KEYSLOT mykey

# Find which node handles a slot
CLUSTER SLOTS
```

## 🔧 Configuration Features

Each node is configured with:
- **Cluster mode enabled**: `cluster-enabled yes`
- **Keyspace notifications**: `notify-keyspace-events "AKEx"`
- **Persistence**: AOF enabled for durability
- **Memory policy**: `allkeys-lru` for automatic eviction
- **Logging**: Notice level for debugging

## 📊 Monitoring

### Check Cluster Health
```bash
# Cluster info from any node
docker exec redis-cluster-1 redis-cli -p 7001 cluster info

# Node status
docker exec redis-cluster-1 redis-cli -p 7001 cluster nodes

# Memory usage
docker exec redis-cluster-1 redis-cli -p 7001 info memory
```

### View Logs
```bash
# View logs for specific node
docker logs redis-cluster-1

# Follow logs in real-time
docker logs -f redis-cluster-1
```

## 🎯 Use Cases for Learning

### 1. Sharding and Hash Tags
Perfect for learning how Redis distributes keys across nodes and how to use hash tags for co-location.

### 2. High Availability
Test failover scenarios by stopping master nodes and observing replica promotion.

### 3. Scaling
Practice adding/removing nodes and resharding data.

### 4. Application Development
Develop cluster-aware applications using libraries like Lettuce (Kotlin/Java).

## 🔗 Connection Strings

For your Kotlin applications:

```kotlin
// Single node connection (will discover cluster)
val client = RedisClient.create("redis://localhost:7001")

// Cluster-aware connection
val clusterClient = RedisClusterClient.create(
    RedisURI.create("redis://localhost:7001"),
    RedisURI.create("redis://localhost:7002"),
    RedisURI.create("redis://localhost:7003")
)
```

## 🚨 Troubleshooting

### Cluster Creation Failed
```bash
# Check if all nodes are running
docker-compose ps

# Manually create cluster
docker exec redis-cluster-1 redis-cli --cluster create \
  localhost:7001 localhost:7002 localhost:7003 \
  localhost:7004 localhost:7005 localhost:7006 \
  --cluster-replicas 1 --cluster-yes
```

### Node Connection Issues
```bash
# Check node configuration
docker exec redis-cluster-1 redis-cli -p 7001 config get cluster-*

# Reset cluster if needed
docker-compose down -v
docker-compose up -d
```

### Performance Testing
```bash
# Benchmark cluster performance
docker exec redis-cluster-1 redis-benchmark -h localhost -p 7001 -c 50 -n 10000
```

## 📚 Learning Resources

- [Redis Cluster Tutorial](https://redis.io/topics/cluster-tutorial)
- [Redis Cluster Specification](https://redis.io/topics/cluster-spec)
- [Lettuce Redis Client Documentation](https://lettuce.io/core/release/reference/)

Happy learning! 🎉

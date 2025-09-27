#!/bin/bash

echo "🧪 Testing Redis Cluster functionality..."

# Test basic operations
echo "1. Testing basic SET/GET operations:"
docker exec redis-cluster-1 redis-cli -c -p 7001 set test:key1 "Hello from node 1"
docker exec redis-cluster-2 redis-cli -c -p 7002 get test:key1

echo ""
echo "2. Testing hash tag co-location:"
docker exec redis-cluster-1 redis-cli -c -p 7001 set "user:{u1}:name" "Alice"
docker exec redis-cluster-1 redis-cli -c -p 7001 set "user:{u1}:age" "25"
docker exec redis-cluster-1 redis-cli -c -p 7001 set "user:{u1}:city" "New York"

echo ""
echo "3. Getting co-located keys:"
docker exec redis-cluster-1 redis-cli -c -p 7001 mget "user:{u1}:name" "user:{u1}:age" "user:{u1}:city"

echo ""
echo "4. Cluster info:"
docker exec redis-cluster-1 redis-cli -p 7001 cluster info

echo ""
echo "5. Cluster nodes:"
docker exec redis-cluster-1 redis-cli -p 7001 cluster nodes

echo ""
echo "6. Key slot distribution:"
docker exec redis-cluster-1 redis-cli -p 7001 cluster keyslot "test:key1"
docker exec redis-cluster-1 redis-cli -p 7001 cluster keyslot "user:{u1}:name"

echo ""
echo "✅ Cluster test completed!"

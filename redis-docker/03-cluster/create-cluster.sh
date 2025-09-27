#!/bin/bash

echo "🔧 Creating Redis Cluster (using container hostnames on docker network)..."

# Verify nodes are running
for i in 1 2 3 4 5 6; do
  if ! docker ps --format '{{.Names}}' | grep -q "^redis-cluster-$i$"; then
    echo "❌ redis-cluster-$i is not running. Start containers first." >&2
    exit 1
  fi
done

# Create cluster using container hostnames (resolves on redis-cluster-net)
echo "Attempting to create cluster with container hostnames..."
docker exec redis-cluster-1 redis-cli --cluster create \
  redis-cluster-1:7001 redis-cluster-2:7002 redis-cluster-3:7003 \
  redis-cluster-4:7004 redis-cluster-5:7005 redis-cluster-6:7006 \
  --cluster-replicas 1 --cluster-yes

# Check cluster status
echo ""
echo "📊 Cluster Status:"
docker exec redis-cluster-1 redis-cli -p 7001 cluster info

echo ""
echo "📋 Cluster Nodes:"
docker exec redis-cluster-1 redis-cli -p 7001 cluster nodes

echo ""
echo "✅ Cluster setup complete!"

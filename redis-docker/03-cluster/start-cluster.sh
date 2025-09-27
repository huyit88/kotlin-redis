#!/bin/bash

echo "🚀 Starting Redis Cluster (6 nodes: 3 masters + 3 replicas) on docker network..."

set -e

echo "🧼 Cleaning up any existing containers with the same names..."
for i in 1 2 3 4 5 6; do
  docker rm -f redis-cluster-$i >/dev/null 2>&1 || true
done

# Start all Redis nodes
docker compose up -d --remove-orphans

echo "⏳ Waiting for all nodes to be ready..."

# Wait until each node responds to PING
for i in 1 2 3 4 5 6; do
  echo "  - Waiting for redis-cluster-$i to be ready..."
  for attempt in $(seq 1 30); do
    if docker exec redis-cluster-$i sh -c "redis-cli -p 700$i ping" 2>/dev/null | grep -q PONG; then
      echo "    redis-cluster-$i is ready."
      break
    fi
    sleep 1
    if [ "$attempt" = "30" ]; then
      echo "❌ redis-cluster-$i did not become ready in time." >&2
      exit 1
    fi
  done
done

echo "🧩 Creating the Redis Cluster (masters + replicas)..."
./create-cluster.sh

echo "📊 Checking cluster status..."
docker exec redis-cluster-1 redis-cli -p 7001 cluster info | grep cluster_state || echo "Cluster not yet initialized"

echo ""
echo "✅ Redis Cluster is running!"
echo ""
echo "📋 Quick commands:"
echo "  • Test cluster:     ./test-cluster.sh"
echo "  • Connect to node:  docker exec -it redis-cluster-1 redis-cli -c -p 7001"
echo "  • View logs:        docker logs redis-cluster-1"
echo "  • Stop cluster:     ./stop-cluster.sh"
echo ""
echo "🔗 Connection endpoints:"
echo "  • Node 1: localhost:7001"
echo "  • Node 2: localhost:7002" 
echo "  • Node 3: localhost:7003"
echo "  • Node 4: localhost:7004"
echo "  • Node 5: localhost:7005"
echo "  • Node 6: localhost:7006"

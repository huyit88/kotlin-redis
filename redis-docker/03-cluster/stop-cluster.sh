#!/bin/bash

echo "🛑 Stopping Redis Cluster..."

# Stop and remove all containers and volumes
docker compose down -v

echo "🧹 Cleaning up cluster data..."

# Remove any leftover cluster state files (if running locally)
rm -f nodes-*.conf 2>/dev/null || true

echo "✅ Redis Cluster stopped and cleaned up!"
echo ""
echo "💡 To start again: ./start-cluster.sh"

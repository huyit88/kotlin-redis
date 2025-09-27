# Kotlin Redis Playground

A learning repository for exploring Redis with Kotlin, organized by topics with minimal setup and no standard folder structure.

## Project Structure

```
kotlin-redis-playground/
├── build.gradle.kts          # Root shared config with common dependencies
├── settings.gradle.kts       # Auto-include all lesson folders
├── common/                   # Shared library module
│   ├── RedisConfig.kt        # Centralized Redis connection configuration
│   └── build.gradle.kts      # Library configuration
├── 01-ping-pong/            # Ping-pong Redis demo
│   ├── Demo.kt              # Redis ping examples
│   └── build.gradle.kts     # Module-specific configuration
├── 02-simple-counter/       # Redis counter demo
│   ├── Demo.kt              # Redis increment example
│   └── build.gradle.kts     # Module-specific configuration
├── redis-docker/            # Docker configurations for Redis
│   ├── 01-single-instance/  # Single Redis instance
│   ├── 02-sentinel/         # Redis Sentinel setup
│   └── 03-cluster/          # Redis Cluster setup
└── README.md
```

## Key Features

- **Flat folder structure**: No `src/` folders - Kotlin files are placed directly in each topic folder
- **Shared configuration**: Common Redis connection settings in `common/RedisConfig.kt`
- **Minimal setup**: Each topic is a Gradle subproject with minimal configuration
- **No code duplication**: All modules use the shared `RedisConfig.CONN` instead of hardcoded connection strings

## Prerequisites

- Java 24+ (JVM target)
- Gradle (wrapper included)
- Redis server running (default: `localhost:6379`)

## Running Lessons

### Run a single lesson

```bash
./gradlew :01-ping-pong:run
./gradlew :02-simple-counter:run
```

### Build the common module

```bash
./gradlew :common:build
```

### Run all tests

```bash
./gradlew build
```

## Redis Configuration

The Redis connection is centrally configured in `common/RedisConfig.kt`:

```kotlin
package com.example.shared

object RedisConfig {
    const val CONN = "redis://localhost:6379/0"
}
```

All modules import and use this shared configuration:

```kotlin
import com.example.shared.RedisConfig

// Use the shared connection string
val client = RedisClient.create(RedisConfig.CONN)
```

## Adding New Topics

To add a new Redis learning topic:

1. **Create a new folder** (e.g., `03-hash-operations/`)
2. **Add your Kotlin files** directly in the folder
3. **Create a `build.gradle.kts`** if you need to override the mainClass:

```kotlin
tasks.named<JavaExec>("run") {
    mainClass.set("YourMainClassKt")
}
```

4. **Import the shared Redis config**:

```kotlin
import com.example.shared.RedisConfig

fun main() {
    val client = RedisClient.create(RedisConfig.CONN)
    // Your Redis operations here
}
```

5. **Run your new topic**:

```bash
./gradlew :03-hash-operations:run
```

## Dependencies

- **Kotlin**: 2.2.0
- **JVM Target**: 24
- **Redis Client**: Lettuce 6.2.0.RELEASE
- **Build System**: Gradle with Kotlin DSL

## Docker Redis Setup

The `redis-docker/` folder contains Docker Compose configurations for different Redis setups:

- **Single Instance**: Basic Redis server
- **Sentinel**: Redis with high availability
- **Cluster**: Redis cluster for horizontal scaling

To use with Docker:

```bash
cd redis-docker/01-single-instance
docker-compose up -d
```

## Project Benefits

- **Eliminates duplication**: No more hardcoded Redis connection strings
- **Easy maintenance**: Change Redis settings in one place
- **Scalable structure**: Add new topics without configuration overhead
- **Learning focused**: Minimal boilerplate, maximum Redis exploration
- **Consistent setup**: All modules follow the same pattern

## Troubleshooting

### Common Issues

1. **Redis connection failed**: Ensure Redis server is running on `localhost:6379`
2. **Module not found**: Run `./gradlew :common:build` first
3. **Compilation errors**: Check that you're importing `com.example.shared.RedisConfig`

### Build Commands

```bash
# Clean and rebuild everything
./gradlew clean build

# Build specific module
./gradlew :01-ping-pong:build

# Run with debug info
./gradlew :01-ping-pong:run --info
```

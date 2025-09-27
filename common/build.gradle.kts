plugins {
    kotlin("jvm")
    `java-library`
}

repositories {
    mavenCentral()
}

dependencies {
    implementation(kotlin("stdlib"))
    implementation("io.lettuce:lettuce-core:6.8.0.RELEASE")
}

// Kotlin files directly in the Common folder
extensions.configure<org.gradle.api.tasks.SourceSetContainer> {
    named("main") {
        java.srcDirs(".")
    }
}

java {
    sourceCompatibility = JavaVersion.VERSION_24
    targetCompatibility = JavaVersion.VERSION_24
}

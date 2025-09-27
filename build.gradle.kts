plugins {
    kotlin("jvm") version "2.2.0" apply false
}

subprojects {
    if (name != "common") {
        apply(plugin = "org.jetbrains.kotlin.jvm")
        apply(plugin = "application")

        repositories {
            mavenCentral()
        }

        dependencies {
            add("implementation", kotlin("stdlib"))
            add("implementation", "io.lettuce:lettuce-core:6.8.0.RELEASE")
            add("implementation", "org.jetbrains.kotlinx:kotlinx-coroutines-core:1.8.0")
            add("implementation", project(":common"))
        }

        // Kotlin files directly in each folder
        extensions.configure<org.gradle.api.tasks.SourceSetContainer> {
            named("main") {
                java.srcDirs(".")
            }
        }

        // Set JVM target for Kotlin compiler
        tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
            compilerOptions {
                jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_24)
            }
        }

        tasks.named<JavaExec>("run") {
            mainClass.set("DemoKt")
        }
    }
}

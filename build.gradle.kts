import org.jetbrains.kotlin.gradle.tasks.KotlinCompile
import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar

plugins {
    kotlin("jvm") version "1.9.22"
    kotlin("kapt") version "1.9.22"
    kotlin("plugin.serialization") version "1.9.22"
    application
    id("com.github.johnrengelman.shadow") version "8.1.1"
}

group = "io.github.boyocodereview"
version = "1.0.0"

repositories {
    mavenCentral()
}

dependencies {
    // CLI Framework
    implementation("info.picocli:picocli:4.7.5")
    kapt("info.picocli:picocli-codegen:4.7.5")

    // YAML parsing for config
    implementation("com.charleskorn.kaml:kaml:0.55.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.2")

    // Kotlin Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.7.3")

    // Testing
    testImplementation(kotlin("test"))
    testImplementation("org.junit.jupiter:junit-jupiter:5.10.1")
}

application {
    mainClass.set("io.github.boyocodereview.cli.MainKt")
}

tasks.withType<KotlinCompile> {
    kotlinOptions {
        // Use Java 11 as minimum, works with 11, 17, 21, etc.
        jvmTarget = "11"
        freeCompilerArgs = listOf("-Xjsr305=strict")
    }
}

java {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
}

tasks.test {
    useJUnitPlatform()
}

// Create fat JAR
tasks.named<ShadowJar>("shadowJar") {
    archiveBaseName.set("boyo-code-reviewer")
    archiveClassifier.set("")
    archiveVersion.set("")
    manifest {
        attributes["Main-Class"] = "io.github.boyocodereview.cli.MainKt"
    }
    mergeServiceFiles()
}

// Create distribution with scripts
tasks.register("dist") {
    dependsOn("shadowJar")
    doLast {
        val distDir = file("${layout.buildDirectory.get()}/dist")
        distDir.mkdirs()

        // Unix script
        file("$distDir/boyo-review").apply {
            writeText("""
                |#!/bin/bash
                |SCRIPT_DIR="${'$'}(cd "${'$'}(dirname "${'$'}0")" && pwd)"
                |java -jar "${'$'}SCRIPT_DIR/boyo-code-reviewer.jar" "${'$'}@"
            """.trimMargin())
            setExecutable(true)
        }

        // Windows script
        file("$distDir/boyo-review.bat").writeText("""
            |@echo off
            |java -jar "%~dp0boyo-code-reviewer.jar" %*
        """.trimMargin())

        // Copy JAR
        copy {
            from("${layout.buildDirectory.get()}/libs/boyo-code-reviewer.jar")
            into(distDir)
        }
        
        println("Distribution created at: $distDir")
    }
}

kapt {
    arguments {
        arg("project", "${project.group}/${project.name}")
    }
}

plugins {
    kotlin("jvm")
    kotlin("plugin.serialization") version "2.5.0"
}

group = "ru.nsu.photoflow"
version = "unspecified"

repositories {
    mavenCentral()
}

dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
    implementation("org.apache.groovy:groovy:6.0.1")
    testImplementation(kotlin("test"))
}

kotlin {
    jvmToolchain(21)
}

tasks.test {
    useJUnitPlatform()
}
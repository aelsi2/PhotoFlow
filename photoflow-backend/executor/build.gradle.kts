plugins {
    kotlin("jvm")
    application
}

group = "ru.nsu.photoflow"
version = "unspecified"

repositories {
    mavenCentral()
}

dependencies {
    implementation(project(":core"))
    implementation(project(":scheduler"))
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
    implementation("org.apache.groovy:groovy:6.0.1")
    implementation("commons-cli:commons-cli:1.11.0")
    implementation("com.google.guava:guava:33.8.0-jre")
    testImplementation(kotlin("test"))
}

kotlin {
    jvmToolchain(21)
}

application {
    mainClass = "ru.nsu.photoflow.executor.AppKt"
}

tasks.test {
    useJUnitPlatform()
}
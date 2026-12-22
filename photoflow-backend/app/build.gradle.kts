plugins {
    // Apply the shared build logic from a convention plugin.
    // The shared code is located in `buildSrc/src/main/kotlin/kotlin-jvm.gradle.kts`.
    id("buildsrc.convention.kotlin-jvm")

    // Apply the Application plugin to add support for building an executable JVM application.
    application

    alias(libs.plugins.kotlinPluginSerialization)
    alias(libs.plugins.ktor)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.detekt)
}

dependencies {
    implementation(project(":core"))
    implementation(project(":scheduler"))
    implementation(project(":solver"))
    runtimeOnly(project(":executor"))
    implementation("org.apache.groovy:groovy:6.0.1")
    // Ktor
    implementation(platform(libs.ktor.bom))
    implementation(platform(libs.netty.bom))
    implementation(libs.ktor.server.core)
    implementation(libs.ktor.server.netty)
    implementation(libs.ktor.server.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)
    implementation(libs.ktor.server.status.pages)

    // Koin
    implementation(platform(libs.koin.bom))
    implementation(libs.koin.ktor)
    implementation(libs.koin.logger.slf4j)

    // Swagger
    implementation(libs.ktor.server.swagger)

    // Config
    implementation(libs.ktoml.core)

    // SQLite
    implementation(libs.sqlite.jdbc)
    implementation(libs.bundles.exposed)

    // Logging
    implementation(libs.logback.classic)

    // Tests
    testImplementation(libs.koin.test.junit5)
    testImplementation(libs.ktor.server.test.host)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

application {
    // Define the Fully Qualified Name for the application main class
    // (Note that Kotlin compiles `App.kt` to a class with FQN `com.example.app.AppKt`.)
    mainClass = "ru.nsu.photoflow.AppKt"
}

tasks.test {
    val runtime = classpath
    doFirst { systemProperty("photoflow.executor.classpath", runtime.asPath) }
}

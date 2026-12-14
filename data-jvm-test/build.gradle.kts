// Test-only: compiles the Android-free sources of :data for the JVM, so the database can be tested without an SDK.
plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.ksp)
}

kotlin {
    jvmToolchain(17)
    compilerOptions { allWarningsAsErrors.set(true) }
}

sourceSets.main {
    kotlin.srcDir("../data/src/main/kotlin")
}

ksp {
    arg("room.schemaLocation", "$projectDir/build/schemas")
}

dependencies {
    implementation(project(":engine"))
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.datastore.preferences)
    ksp(libs.androidx.room.compiler)
    testImplementation(kotlin("test-junit5"))
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.androidx.sqlite.bundled)
    testImplementation(libs.kotlinx.coroutines.core)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test { useJUnitPlatform() }

tasks.register("assembleDebug") { dependsOn("assemble") }

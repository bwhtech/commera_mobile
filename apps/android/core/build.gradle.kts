plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okhttp)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
}

tasks.withType<Test>().configureEach {
    environment("COMMERA_REPO_ROOT", rootProject.projectDir.parentFile.parentFile.absolutePath)
    System.getenv("TMPDIR")?.takeIf { it.isNotBlank() }?.let { systemProperty("java.io.tmpdir", it) }
    System.getenv("MAVEN_REPO_LOCAL")?.takeIf { it.isNotBlank() }?.let { systemProperty("maven.repo.local", it) }
}

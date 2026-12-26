import java.util.Properties

plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}

kotlin {
    jvmToolchain(17)
}

application {
    mainClass = "com.proxy.eval.CompareLanguagesKt"
}

dependencies {
    implementation(project(":sarvam"))
}

tasks.named<JavaExec>("run") {
    val file = rootProject.file("local.properties")
    val key = Properties().apply { if (file.exists()) file.inputStream().use(::load) }.getProperty("sarvam.api.key", "")
    environment("SARVAM_API_KEY", key)
}

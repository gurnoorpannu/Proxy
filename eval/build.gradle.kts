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

val sarvamApiKey: String = rootProject.file("local.properties").let { file ->
    Properties().apply { if (file.exists()) file.inputStream().use(::load) }.getProperty("sarvam.api.key", "")
}

tasks.named<JavaExec>("run") {
    environment("SARVAM_API_KEY", sarvamApiKey)
}

tasks.register<JavaExec>("simulateCall") {
    description = "Plays a 16 kHz mono WAV file to Proxy as if it were a call. No phone is used."
    mainClass = "com.proxy.eval.SimulateCallKt"
    classpath = sourceSets["main"].runtimeClasspath
    workingDir = rootDir
    environment("SARVAM_API_KEY", sarvamApiKey)
}

tasks.register<JavaExec>("replay") {
    description = "Runs the decision logic on a saved transcript. No phone and no audio."
    mainClass = "com.proxy.eval.ReplayTranscriptKt"
    classpath = sourceSets["main"].runtimeClasspath
    workingDir = rootDir
    environment("SARVAM_API_KEY", sarvamApiKey)
}

tasks.register<JavaExec>("calls") {
    description = "Runs the scripted calls in eval/calls.txt through the real Prism. No phone and no audio."
    mainClass = "com.proxy.eval.ScriptedCallsKt"
    classpath = sourceSets["main"].runtimeClasspath
    workingDir = rootDir
    args("eval/calls.txt")
    environment("SARVAM_API_KEY", sarvamApiKey)
}

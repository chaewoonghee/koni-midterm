plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
}
allprojects { dependencyLocking { lockAllConfigurations() } }
// Pin and verify the native artifact used by the Linux CI as well as this Windows host.
val ciNativeTools by configurations.creating
dependencies {
    ciNativeTools("com.android.tools.build:aapt2:${libs.versions.aapt2.get()}:linux@jar")
}
val verifyCiNativeTools by tasks.registering {
    group = "verification"
    doLast { ciNativeTools.files.forEach { check(it.isFile) } }
}
subprojects {
    tasks.withType<JavaCompile>().configureEach { options.encoding = "UTF-8" }
}
val pythonExecutable = providers.gradleProperty("pythonExecutable").orElse("python")
val verifyArchitecture by tasks.registering(Exec::class) {
    group = "verification"
    commandLine(pythonExecutable.get(), "tools/check_architecture.py")
}
val testArchitecture by tasks.registering(Exec::class) {
    group = "verification"
    commandLine(pythonExecutable.get(), "-m", "unittest", "discover", "-s", "tools/tests", "-v")
}
val verifySourceHygiene by tasks.registering(Exec::class) {
    group = "verification"
    commandLine(pythonExecutable.get(), "tools/check_sources.py")
}
tasks.register("verifyPhase1") {
    group = "verification"
    dependsOn(verifyArchitecture, testArchitecture, verifySourceHygiene, verifyCiNativeTools, ":core:test", ":testkit:test", ":app:testDebugUnitTest", ":app:assembleDebug", ":app:lintDebug")
}

val nodeExecutable = providers.gradleProperty("nodeExecutable").orElse("node")
val verifyCatalog by tasks.registering(Exec::class) {
    group = "verification"
    commandLine(nodeExecutable.get(), "tools/export-catalog.mjs", "--check")
}
val testCatalog by tasks.registering(Exec::class) {
    group = "verification"
    commandLine(nodeExecutable.get(), "--test", "tools/tests/catalog.test.mjs")
}
tasks.register("verifyPhase2") {
    group = "verification"
    dependsOn("verifyPhase1", verifyCatalog, testCatalog)
}

val verifyLearningReference by tasks.registering(Exec::class) {
    group = "verification"
    commandLine(nodeExecutable.get(), "tools/export-learning-reference.mjs", "--check")
}
tasks.register("verifyPhase3Core") {
    group = "verification"
    dependsOn(verifyArchitecture, testArchitecture, verifySourceHygiene, ":core:test", ":testkit:test")
}
tasks.register("verifyPhase3") {
    group = "verification"
    dependsOn("verifyPhase2", verifyLearningReference)
}

tasks.register("verifyPhase4") {
    group = "verification"
    dependsOn("verifyPhase3", ":adapters:assembleDebugAndroidTest", ":app:assembleDebugAndroidTest")
}

tasks.register("verifyPhase5") {
    group = "verification"
    dependsOn("verifyPhase4")
}

tasks.register("verifyPhase6") {
    group = "verification"
    dependsOn("verifyPhase5")
}

tasks.register("verifyPhase7") {
    group = "verification"
    dependsOn("verifyPhase6")
}

tasks.register("verifyPhase8") {
    group = "verification"
    dependsOn("verifyPhase7", ":core:test", ":testkit:test", ":app:testDebugUnitTest", ":app:assembleDebug",
        ":app:lintDebug", ":adapters:assembleDebugAndroidTest", ":app:assembleDebugAndroidTest")
}

tasks.register("verifyPhase9") {
    group = "verification"
    dependsOn("verifyPhase8", ":core:test", ":testkit:test", ":app:testDebugUnitTest", ":app:assembleDebug",
        ":app:lintDebug", ":adapters:assembleDebugAndroidTest", ":app:assembleDebugAndroidTest")
}

tasks.register("verifyPhase10") {
    group = "verification"
    dependsOn("verifyPhase9", ":core:test", ":testkit:test", ":app:testDebugUnitTest", ":app:assembleDebug",
        ":app:lintDebug", ":adapters:assembleDebugAndroidTest", ":app:assembleDebugAndroidTest")
}

tasks.register("verifyPhase11") {
    group = "verification"
    dependsOn("verifyPhase10", ":core:test", ":testkit:test", ":app:testDebugUnitTest", ":app:assembleDebug",
        ":app:assembleRelease", ":app:lintDebug", ":adapters:assembleDebugAndroidTest", ":app:assembleDebugAndroidTest")
}

tasks.register("verifyPhase12") {
    group = "verification"
    dependsOn("verifyPhase11", ":core:test", ":testkit:test", ":app:testDebugUnitTest", ":app:assembleDebug",
        ":app:assembleRelease", ":app:lintDebug", ":adapters:assembleDebugAndroidTest", ":app:assembleDebugAndroidTest")
}

tasks.register("verifyPhase13") {
    group = "verification"
    dependsOn("verifyPhase12", ":core:test", ":testkit:test", ":app:testDebugUnitTest", ":app:assembleDebug",
        ":app:assembleRelease", ":app:lintDebug", ":adapters:assembleDebugAndroidTest", ":app:assembleDebugAndroidTest")
}

tasks.register("verifyPhase14") {
    group = "verification"
    dependsOn("verifyPhase13", ":core:test", ":testkit:test", ":app:testDebugUnitTest", ":app:assembleDebug",
        ":app:assembleRelease", ":app:lintDebug", ":adapters:assembleDebugAndroidTest", ":app:assembleDebugAndroidTest")
}

tasks.register("verifyPhase15") {
    group = "verification"
    dependsOn("verifyPhase14", ":core:test", ":testkit:test", ":app:testDebugUnitTest", ":app:assembleDebug",
        ":app:assembleRelease", ":app:lintDebug", ":adapters:assembleDebugAndroidTest", ":app:assembleDebugAndroidTest")
}

tasks.register("verifyPhase16") {
    group = "verification"
    dependsOn("verifyPhase15", "testCatalog", ":core:test", ":testkit:test", ":app:testDebugUnitTest", ":app:assembleDebug",
        ":app:assembleRelease", ":app:lintDebug", ":adapters:assembleDebugAndroidTest", ":app:assembleDebugAndroidTest")
}

tasks.register("verifyPhase17") {
    group = "verification"
    dependsOn("verifyPhase16", ":core:test", ":testkit:test", ":adapters:testDebugUnitTest", ":app:testDebugUnitTest",
        ":app:assembleDebug", ":app:assembleRelease", ":app:lintDebug", ":adapters:assembleDebugAndroidTest", ":app:assembleDebugAndroidTest")
}

tasks.register("verifyPhase18") {
    group = "verification"
    dependsOn("verifyPhase17", ":core:test", ":testkit:test", ":adapters:testDebugUnitTest", ":app:testDebugUnitTest",
        ":app:assembleDebug", ":app:assembleRelease", ":app:lintDebug", ":adapters:assembleDebugAndroidTest", ":app:assembleDebugAndroidTest")
}

tasks.register("verifyPhase19") {
    group = "verification"
    dependsOn("verifyPhase18", ":core:test", ":testkit:test", ":adapters:testDebugUnitTest", ":app:testDebugUnitTest",
        ":app:assembleDebug", ":app:assembleRelease", ":app:lintDebug", ":adapters:assembleDebugAndroidTest", ":app:assembleDebugAndroidTest")
}

tasks.register("verifyPhase20") {
    group = "verification"
    dependsOn("verifyPhase19", ":core:test", ":testkit:test", ":adapters:testDebugUnitTest", ":app:testDebugUnitTest",
        ":app:assembleDebug", ":app:assembleRelease", ":app:lintDebug", ":adapters:assembleDebugAndroidTest", ":app:assembleDebugAndroidTest")
}

tasks.register("verifyPhase21") {
    group = "verification"
    dependsOn("verifyPhase20", ":core:test", ":testkit:test", ":adapters:testDebugUnitTest", ":app:testDebugUnitTest",
        ":app:assembleDebug", ":app:assembleRelease", ":app:lintDebug", ":adapters:assembleDebugAndroidTest", ":app:assembleDebugAndroidTest")
}

tasks.register("verifyPhase22") {
    group = "verification"
    dependsOn("verifyPhase21", ":core:test", ":testkit:test", ":adapters:testDebugUnitTest", ":app:testDebugUnitTest",
        ":app:assembleDebug", ":app:assembleRelease", ":app:lintDebug", ":adapters:assembleDebugAndroidTest", ":app:assembleDebugAndroidTest")
}

tasks.register("verifyPhase23") {
    group = "verification"
    dependsOn("verifyPhase22", ":app:connectedDebugAndroidTest", ":adapters:connectedDebugAndroidTest")
}

tasks.register("verifyPhase24") {
    group = "verification"
    dependsOn("verifyPhase23", ":app:assembleRelease", ":app:lintRelease")
}

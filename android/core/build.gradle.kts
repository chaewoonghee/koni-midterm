plugins { alias(libs.plugins.kotlin.jvm) }
kotlin { jvmToolchain(17) }
dependencies {
    implementation(libs.coroutines.core)
    testImplementation(libs.junit)
    testImplementation(libs.coroutines.test)
}

tasks.register<Test>("offlineMemoryRegression") {
    description = "Checks the 100-card offline renderer with a 96 MiB heap."
    group = "verification"
    dependsOn(tasks.named("testClasses"))
    testClassesDirs = sourceSets["test"].output.classesDirs
    classpath = sourceSets["test"].runtimeClasspath
    maxHeapSize = "96m"
    filter { includeTestsMatching("com.koni.core.OfflineStudyHtmlTest.largeOfflinePackRendersOneHundredCardsWithinABoundedHeap") }
}

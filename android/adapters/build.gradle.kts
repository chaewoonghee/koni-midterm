import java.security.MessageDigest

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.ksp)
}
android {
    namespace = "com.koni.adapters"
    compileSdk = 36
    defaultConfig {
        minSdk = 26
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
kotlin { jvmToolchain(17) }
ksp { arg("room.schemaLocation", "$projectDir/schemas") }

// Package the already versioned source media without duplicating binaries in Git.
val catalogMedia = layout.buildDirectory.dir("generated/catalogAssets")
android.sourceSets.getByName("main").assets.srcDir(catalogMedia)
val prepareCatalogMedia by tasks.registering(Sync::class) {
    val manifest = file("bundle-files.tsv")
    inputs.file(manifest)
    val entries = manifest.readLines().filter { it.isNotBlank() }.map { it.split('\t') }
    into(catalogMedia)
    entries.forEach { entry ->
        from(rootProject.file("../${entry[0]}")) { into("koni/files/" + entry[1].substringBeforeLast('/', "")) }
    }
    doFirst {
        entries.forEach { entry ->
            val source = rootProject.file("../${entry[0]}")
            val actual = MessageDigest.getInstance("SHA-256").digest(source.readBytes())
                .joinToString("") { "%02x".format(it) }
            check(actual == entry[2]) { "Catalog media hash mismatch: ${entry[0]}" }
        }
    }
}
tasks.named("preBuild") { dependsOn(prepareCatalogMedia, rootProject.tasks.named("verifyCatalog")) }
dependencies {
    implementation(project(":core"))
    implementation(libs.room.runtime)
    implementation(libs.datastore.preferences)
    implementation(libs.androidx.core)
    implementation(libs.coroutines.android)
    ksp(libs.room.compiler)
    androidTestImplementation(project(":testkit"))
    androidTestImplementation(libs.room.testing)
    implementation(libs.mlkit.korean)
    androidTestImplementation(libs.android.test.runner)
    androidTestImplementation(libs.android.test.junit)
    testImplementation(libs.junit)
}

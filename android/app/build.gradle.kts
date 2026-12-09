plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}
android {
    namespace = "com.koni.app"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.chaewoong.koni"
        minSdk = 26
        targetSdk = 36
        versionCode = 50
        versionName = "0.26.4"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        val nearbyBaseUrl = providers.gradleProperty("nearbyApiBaseUrl").orElse("").get().replace("\\", "\\\\").replace("\"", "\\\"")
        buildConfigField("String", "NEARBY_API_BASE_URL", "\"$nearbyBaseUrl\"")
        val communityBaseUrl = providers.gradleProperty("communityApiBaseUrl").orElse("").get().replace("\\", "\\\\").replace("\"", "\\\"")
        buildConfigField("String", "COMMUNITY_API_BASE_URL", "\"$communityBaseUrl\"")
    }
    buildFeatures { compose = true; buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
    androidResources { noCompress += "wav" }
}
kotlin { jvmToolchain(17) }
dependencies {
    implementation(project(":core"))
    implementation(project(":adapters"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material)
    implementation(libs.compose.icons)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.viewmodel)
    implementation(libs.lifecycle.runtime)
    implementation(libs.navigation)
    implementation(libs.serialization)
    implementation(libs.coroutines.android)
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.test.manifest)
    testImplementation(project(":testkit"))
    testImplementation(libs.junit)
    testImplementation(libs.coroutines.test)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test)
    androidTestImplementation(libs.android.test.runner)
    androidTestImplementation(libs.android.test.junit)
}

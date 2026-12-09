plugins { alias(libs.plugins.kotlin.jvm) }
kotlin { jvmToolchain(17) }
dependencies {
    api(project(":core"))
    api(libs.coroutines.test)
    testImplementation(libs.junit)
}

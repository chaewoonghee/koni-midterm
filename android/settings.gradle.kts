pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "KoniAndroid"
if (providers.gradleProperty("coreOnly").orNull == "true") {
    include(":core", ":testkit")
} else {
    include(":app", ":core", ":adapters", ":testkit")
}

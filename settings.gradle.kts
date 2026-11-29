pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "NinimumNative"
// shared  = common Kotlin code for every Ninimum app (server calls, models, rules); iOS uses it later.
// customer = customer app (com.ninimum.app); courier = courier app (com.ninimum.delivery); warehouse = warehouse app (com.ninimum.warehouse).
include(":shared", ":customer", ":courier", ":warehouse")

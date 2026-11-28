pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "NinimumNative"
// shared  = common Kotlin code for every Ninimum app (server calls, models, rules); iOS uses it later.
// customer = customer Android app (com.ninimum.app). courier / warehouse come later as their own modules.
include(":shared", ":customer")

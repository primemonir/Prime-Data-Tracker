// Offline VM build uses a prefetched local Maven repo; anywhere else the
// public repositories are used. Override with PM_LOCAL_MAVEN env var.
pluginManagement {
    repositories {
        val local = java.io.File(System.getenv("PM_LOCAL_MAVEN") ?: "/home/hatch/workspace/local-maven")
        if (local.isDirectory) maven { url = uri(local) }
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        val local = java.io.File(System.getenv("PM_LOCAL_MAVEN") ?: "/home/hatch/workspace/local-maven")
        if (local.isDirectory) maven { url = uri(local) }
        google()
        mavenCentral()
    }
}
rootProject.name = "PrimeDataTracker"
include(":app")

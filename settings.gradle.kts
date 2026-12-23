pluginManagement {
    repositories {
        google()
        mavenCentral {
            System.getenv("SETTAI_MAVEN_CENTRAL_MIRROR")?.let { url = uri(it) }
        }
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral {
            System.getenv("SETTAI_MAVEN_CENTRAL_MIRROR")?.let { url = uri(it) }
        }
    }
}
rootProject.name = "MonkeyCompanion"
include(":app")
include(":desktop")

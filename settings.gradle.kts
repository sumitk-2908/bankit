import org.gradle.api.initialization.resolve.RepositoriesMode

pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "Bankit"

include(":app")
include(":core:model")
include(":core:money")
include(":core:crypto")
include(":core:database")
include(":core:designsystem")
include(":core:testing")
include(":core:database-spike")
include(":domain:vault")

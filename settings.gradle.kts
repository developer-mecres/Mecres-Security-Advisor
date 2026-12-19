pluginManagement {
    includeBuild("build-logic")
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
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

rootProject.name = "mecres-security-advisor"

// The app. Its folder follows the handoff layout (app/security).
include(":app")
project(":app").projectDir = file("app/security")

// Shared Mecres core: identical copy in the SMS Organizer repo (see core/VERSION).
include(":core:common", ":core:designsystem", ":core:ui", ":core:l10n", ":core:telemetry", ":core:config", ":core:network", ":core:ai", ":core:testing")

// Security Advisor modules (section 3 of the handoff).
include(
    ":security:model", ":security:risk", ":security:shield", ":security:identity", ":security:passwords",
    ":security:resources", ":security:data", ":security:scanner", ":security:device", ":security:watch",
    ":security:alerts", ":security:integrity",
    ":security:feature-home", ":security:feature-apps", ":security:feature-identity", ":security:feature-shield",
    ":security:feature-settings", ":security:feature-onboarding",
)

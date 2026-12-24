plugins {
    alias(libs.plugins.mecres.android.application)
    alias(libs.plugins.mecres.android.compose)
    alias(libs.plugins.mecres.hilt)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.mecres.securityadvisor"
    // PROVISIONAL (Arif to confirm; permanent once on Play): matches the com.mecres.* family.
    defaultConfig {
        applicationId = "com.mecres.securityadvisor"
        // Placeholders until Arif sends them. Empty means the SDK stays off.
        buildConfigField("String", "SENTRY_DSN", "\"${providers.gradleProperty("mecresSentryDsn").getOrElse("")}\"")
        buildConfigField("String", "POSTHOG_KEY", "\"${providers.gradleProperty("mecresPosthogKey").getOrElse("")}\"")
        buildConfigField("String", "POSTHOG_HOST", "\"https://eu.i.posthog.com\"")
        buildConfigField("String", "WORKER_BASE_URL", "\"${providers.gradleProperty("mecresWorkerUrl").orNull?.ifBlank { null } ?: "https://api.mecres.invalid/"}\"")
        buildConfigField("long", "PLAY_CLOUD_PROJECT", (providers.gradleProperty("mecresPlayCloudProject").orNull?.ifBlank { null } ?: "0") + "L")
    }
    buildFeatures { buildConfig = true }
    androidResources { generateLocaleConfig = false }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:ui"))
    implementation(project(":core:l10n"))
    implementation(project(":core:telemetry"))
    implementation(project(":core:config"))
    implementation(project(":core:network"))
    implementation(project(":core:ai"))
    implementation(project(":security:model"))
    implementation(project(":security:risk"))
    implementation(project(":security:shield"))
    implementation(project(":security:identity"))
    implementation(project(":security:passwords"))
    implementation(project(":security:resources"))
    implementation(project(":security:data"))
    implementation(project(":security:scanner"))
    implementation(project(":security:device"))
    implementation(project(":security:watch"))
    implementation(project(":security:alerts"))
    implementation(project(":security:integrity"))
    implementation(project(":security:feature-home"))
    implementation(project(":security:feature-apps"))
    implementation(project(":security:feature-identity"))
    implementation(project(":security:feature-shield"))
    implementation(project(":security:feature-settings"))
    implementation(project(":security:feature-onboarding"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    implementation(libs.androidx.compose.material3.adaptive)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.sentry.android)
    implementation(libs.posthog.android)

    testImplementation(project(":core:testing"))
}

android {
    buildTypes { getByName("debug") { isPseudoLocalesEnabled = true } }
}

dependencies {
    testImplementation(libs.robolectric)
    testImplementation(libs.junit)
    testImplementation(libs.truth)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)
}

// pr: 6 languages x 3 sizes; full (nightly): all 35 + pseudo-locales x 3 sizes x 2 font scales.
tasks.withType<Test>().configureEach {
    systemProperty("mecres.screenshots", providers.gradleProperty("mecres.screenshots").getOrElse("pr"))
    systemProperty("mecres.repoRoot", rootDir.absolutePath)
}

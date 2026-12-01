plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.spotless)
}

// QA-only app that posts synthetic notifications. Never a dependency of :app, never shipped.
android {
    namespace = "dev.gaferneira.notificapp.qafixture"
    compileSdk = 37

    defaultConfig {
        applicationId = "dev.gaferneira.notificapp.qafixture"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
}

spotless {
    kotlin {
        target("src/**/*.kt")
        ktlint("1.5.0")
            .editorConfigOverride(
                mapOf(
                    "indent_size" to "4",
                    "continuation_indent_size" to "4",
                    "insert_final_newline" to "true",
                    "trim_trailing_whitespace" to "true",
                ),
            )
    }

    kotlinGradle {
        target("*.gradle.kts")
        ktlint("1.5.0")
    }

    format("xml") {
        target("src/**/*.xml")
        trimTrailingWhitespace()
        endWithNewline()
    }
}

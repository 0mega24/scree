import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// The key stays out of the repo. Without this file the release build is not signed.
val signing = File(System.getProperty("user.home"), ".config/scree/signing.properties").takeIf { it.exists() }
    ?.let { file -> Properties().apply { file.inputStream().use(::load) } }

android {
    namespace = "dev.omega24.scree"
    compileSdk = 35

    defaultConfig {
        applicationId = "dev.omega24.scree"
        minSdk = 31
        targetSdk = 35
        versionCode = 3
        versionName = "0.1.2"
    }

    signingConfigs {
        if (signing != null) {
            create("release") {
                storeFile = File(signing.getProperty("storeFile"))
                storePassword = signing.getProperty("password")
                keyAlias = "scree"
                keyPassword = storePassword
            }
        }
    }

    buildTypes {
        debug {
            // Installs beside a release build.
            applicationIdSuffix = ".dev"
            versionNameSuffix = "-dev"
        }
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
    lint {
        warningsAsErrors = true
        // False alarm with Kotlin 2.0: the flagged lambda does assign value.
        disable += "ProduceStateDoesNotAssignValue"
        // Updates are their own change, not a lint failure.
        disable += listOf("GradleDependency", "AndroidGradlePluginVersion", "OldTargetApi")
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.activity:activity-compose:1.9.3")

    testImplementation("junit:junit:4.13.2")
    // Android's own org.json is an empty stub in JVM tests.
    testImplementation("org.json:json:20240303")
}

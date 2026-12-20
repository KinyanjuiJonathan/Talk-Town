plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// CI sets VERSION_CODE to the build number, so every release is newer than the last.
val buildNumber = (System.getenv("VERSION_CODE") ?: "1").toInt()
val buildName = System.getenv("VERSION_NAME") ?: "1.0.$buildNumber"

android {
    namespace = "com.talktown.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.talktown.app"
        minSdk = 23
        targetSdk = 35
        versionCode = buildNumber
        versionName = buildName
    }

    signingConfigs {
        create("release") {
            // Uses the private keystore from GitHub secrets when set, otherwise the bundled dev keystore.
            storeFile = file(System.getenv("KEYSTORE_FILE") ?: rootProject.file("keystore/talktown-dev.jks").path)
            storePassword = System.getenv("KEYSTORE_PASSWORD") ?: "talktown"
            keyAlias = System.getenv("KEY_ALIAS") ?: "talktown"
            keyPassword = System.getenv("KEY_PASSWORD") ?: "talktown"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
        debug {
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
}

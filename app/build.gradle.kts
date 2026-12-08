plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "fr.tidamz.rappels"
    compileSdk = 35

    defaultConfig {
        applicationId = "fr.tidamz.rappels"
        minSdk = 26
        targetSdk = 35
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionName = "1.0." + (System.getenv("GITHUB_RUN_NUMBER") ?: "0")
    }

    // Clé fixe : chaque nouvel APK s'installe par-dessus l'ancien sans perdre les rappels.
    signingConfigs {
        create("rappels") {
            storeFile = rootProject.file("keystore/rappels.jks")
            storePassword = "rappels"
            keyAlias = "rappels"
            keyPassword = "rappels"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("rappels")
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("rappels")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    lint {
        checkReleaseBuilds = false
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.glance:glance-appwidget:1.1.1")
    implementation("androidx.glance:glance-material3:1.1.1")
}

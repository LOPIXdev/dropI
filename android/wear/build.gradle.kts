plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "dev.lopix.dropi.wear"
    compileSdk = 35

    defaultConfig {
        applicationId = "dev.lopix.dropi.wear"
        minSdk = 31
        targetSdk = 35
        versionCode = 1
        versionName = "0.1"
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    sourceSets.named("debug") {
        java.srcDir(rootProject.file("speech-debug/src"))
        manifest.srcFile(rootProject.file("speech-debug/AndroidManifest.xml"))
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(project(":core"))
    implementation(platform(libs.compose.bom))
    implementation(libs.activity.compose)
    implementation(libs.compose.foundation)
    implementation(libs.wear.foundation)
    implementation(libs.wear.material3)
}

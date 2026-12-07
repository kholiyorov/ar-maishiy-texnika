import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "uz.ar.maishiytexnika"
    // SceneView 4.x kutubxonasi compileSdk 37 ni talab qiladi
    compileSdk = 37

    defaultConfig {
        applicationId = "uz.ar.maishiytexnika"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // O'quv loyihasi: release APK ham debug kalit bilan imzolanadi,
            // shunda uni telefonga to'g'ridan-to'g'ri o'rnatish mumkin.
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
    }

    androidResources {
        noCompress += listOf("glb")
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_21)
    }
}

dependencies {
    // AR: ARCore + Filament renderer + Jetpack Compose integratsiyasi
    implementation("io.github.sceneview:arsceneview:4.79.0")

    implementation(platform("androidx.compose:compose-bom:2026.09.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.core:core-ktx:1.19.1")
}

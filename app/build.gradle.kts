import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val nativeBuildEnabled = providers.gradleProperty("smoothrec.nativeBuild").orElse("true").get().toBoolean()
val nativeMixerEnabled = nativeBuildEnabled &&
    providers.gradleProperty("smoothrec.nativeMixer").orElse("false").get().toBoolean()

android {
    namespace = "com.smoothrec.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.smoothrec.app"
        minSdk = 23
        targetSdk = 35
        versionCode = 18
        versionName = "0.7.0"
        buildConfigField(
            "boolean",
            "NATIVE_AUDIO_MIXER_ENABLED",
            nativeMixerEnabled.toString(),
        )
    }

    buildFeatures {
        buildConfig = true
    }

    ndkVersion = "27.2.12479018"

    if (nativeBuildEnabled) {
        externalNativeBuild {
            cmake {
                path = file("src/main/cpp/CMakeLists.txt")
                version = "3.22.1"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    // Media3 Transformer para exportar clips y secuencias editadas.
    implementation("androidx.media3:media3-transformer:1.8.0")
}

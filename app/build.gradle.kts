import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.io.FileInputStream
import java.security.KeyStore
import java.security.MessageDigest
import java.security.cert.X509Certificate
import java.security.interfaces.RSAPublicKey
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val releaseSigningProperties = Properties().apply {
    val signingPropertiesFile = rootProject.file("smoothrec-signing.properties")
    if (signingPropertiesFile.isFile) {
        signingPropertiesFile.inputStream().use { load(it) }
    }
}

fun releaseSigningValue(environmentName: String, propertyName: String): String? =
    providers.environmentVariable(environmentName).orNull?.takeIf { it.isNotBlank() }
        ?: releaseSigningProperties.getProperty(propertyName)?.takeIf { it.isNotBlank() }

val releaseStoreFilePath = releaseSigningValue("SMOOTHREC_RELEASE_STORE_FILE", "storeFile")
val releaseStorePassword = releaseSigningValue("SMOOTHREC_RELEASE_STORE_PASSWORD", "storePassword")
val releaseKeyPassword = releaseSigningValue("SMOOTHREC_RELEASE_KEY_PASSWORD", "keyPassword")
val expectedReleaseCertificateSha256 =
    "69F5008930F5AEC950561F661D584F3A71BE2EAEA3C1F75EF4E8E94137E9476B"
val validateReleaseSigning = tasks.register("validateReleaseSigning") {
    group = "verification"
    description = "Checks the local Release keystore, alias, and expected public certificate fingerprint."

    doLast {
        val missing = buildList {
            if (releaseStoreFilePath.isNullOrBlank()) add("SMOOTHREC_RELEASE_STORE_FILE / storeFile")
            if (releaseStorePassword.isNullOrBlank()) add("SMOOTHREC_RELEASE_STORE_PASSWORD / storePassword")
            if (releaseKeyPassword.isNullOrBlank()) add("SMOOTHREC_RELEASE_KEY_PASSWORD / keyPassword")
        }
        if (missing.isNotEmpty()) {
            throw GradleException(
                "Release signing is not configured. Provide the required values via environment variables " +
                    "or the ignored smoothrec-signing.properties file: ${missing.joinToString()}",
            )
        }

        val keystoreFile = rootProject.file(requireNotNull(releaseStoreFilePath))
        if (!keystoreFile.isFile) {
            throw GradleException("Release keystore file was not found at the configured local path.")
        }

        val keyStore = KeyStore.getInstance("JKS")
        FileInputStream(keystoreFile).use {
            keyStore.load(it, requireNotNull(releaseStorePassword).toCharArray())
        }
        val keyAlias = "smoothrec"
        if (!keyStore.isKeyEntry(keyAlias)) {
            throw GradleException("The Release keystore does not contain the required smoothrec key entry.")
        }
        val certificate = keyStore.getCertificate(keyAlias)
            ?: throw GradleException("The Release key entry has no public certificate.")
        val x509Certificate = certificate as? X509Certificate
            ?: throw GradleException("The Release key entry does not contain an X.509 certificate.")
        val rsaPublicKey = x509Certificate.publicKey as? RSAPublicKey
            ?: throw GradleException("The Release certificate does not use an RSA public key.")
        if (rsaPublicKey.modulus.bitLength() != 2048) {
            throw GradleException("The Release certificate RSA key is not 2048 bits.")
        }
        if (!x509Certificate.sigAlgName.equals("SHA384withRSA", ignoreCase = true)) {
            throw GradleException("The Release certificate is not signed with SHA384withRSA.")
        }
        val actualFingerprint = MessageDigest.getInstance("SHA-256")
            .digest(certificate.encoded)
            .joinToString("") { "%02X".format(it) }
        if (actualFingerprint != expectedReleaseCertificateSha256) {
            throw GradleException("The Release certificate does not match the approved SHA-256 fingerprint.")
        }

        logger.lifecycle("Release signing keystore and expected certificate fingerprint verified.")
    }
}

val nativeBuildEnabled = providers.gradleProperty("smoothrec.nativeBuild").orElse("true").get().toBoolean()
val nativeMixerEnabled = nativeBuildEnabled &&
    providers.gradleProperty("smoothrec.nativeMixer").orElse("false").get().toBoolean()

android {
    namespace = "com.smoothrec.app"
    compileSdk = 35

    signingConfigs {
        create("smoothrecRelease") {
            if (
                !releaseStoreFilePath.isNullOrBlank() &&
                !releaseStorePassword.isNullOrBlank() &&
                !releaseKeyPassword.isNullOrBlank()
            ) {
                storeFile = rootProject.file(releaseStoreFilePath)
                storePassword = releaseStorePassword
                keyAlias = "smoothrec"
                keyPassword = releaseKeyPassword
            }
        }
    }

    defaultConfig {
        applicationId = "com.smoothrec.app"
        minSdk = 23
        targetSdk = 35
        versionCode = 30
        versionName = "1.1.2-CR7PR0MAX"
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
            signingConfig = signingConfigs.getByName("smoothrecRelease")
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
}

tasks.configureEach {
    if (name == "preReleaseBuild" || name == "validateSigningRelease") {
        dependsOn(validateReleaseSigning)
    }
}

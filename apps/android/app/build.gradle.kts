import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use(::load)
    }
}

fun signingValue(propertyName: String, envName: String): String? =
    (keystoreProperties.getProperty(propertyName) ?: System.getenv(envName))?.takeIf { it.isNotBlank() }

val releaseStoreFile = signingValue("storeFile", "JMAILANDROID_KEYSTORE_FILE")
val releaseStorePassword = signingValue("storePassword", "JMAILANDROID_KEYSTORE_PASSWORD")
val releaseKeyAlias = signingValue("keyAlias", "JMAILANDROID_KEY_ALIAS")
val releaseKeyPassword = signingValue("keyPassword", "JMAILANDROID_KEY_PASSWORD")
val hasReleaseSigning = listOf(
    releaseStoreFile,
    releaseStorePassword,
    releaseKeyAlias,
    releaseKeyPassword,
).all { it != null }
val hasGoogleServicesConfig = file("google-services.json").exists()

if (hasGoogleServicesConfig) {
    pluginManager.apply("com.google.gms.google-services")
}

android {
    namespace = "com.jmail.android"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.jkcmail.android"
        minSdk = 26
        targetSdk = 36
        versionCode = 6
        versionName = "0.4.0"
        // Optional baked-in server for first launch. Leave unset for distributable builds so
        // users enter their own jmail server; set `jmail.defaultServerUrl` in a local
        // gradle.properties (or with -P) to pre-fill your own.
        buildConfigField(
            "String",
            "DEFAULT_SERVER_URL",
            "\"${(project.findProperty("jmail.defaultServerUrl") as String? ?: "").trim()}\"",
        )
    }

    signingConfigs {
        create("release") {
            if (hasReleaseSigning) {
                storeFile = file(releaseStoreFile!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // Bundle native debug symbols so Play can symbolicate native crashes/ANRs.
            ndk { debugSymbolLevel = "FULL" }
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
        // Each Bouncy Castle jar carries its own copy.
        resources.excludes += "/META-INF/versions/9/OSGI-INF/MANIFEST.MF"
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.05.00"))
    implementation(platform("com.google.firebase:firebase-bom:34.15.0"))
    implementation("androidx.activity:activity-compose:1.12.4")
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.fragment:fragment-ktx:1.8.9")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.navigation:navigation-compose:2.9.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.10.0")
    implementation("androidx.browser:browser:1.9.0")
    implementation("com.google.firebase:firebase-messaging")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    // OpenPGP, and cleaning up the HTML of messages the server never sees decrypted.
    implementation("org.pgpainless:pgpainless-core:1.7.8")
    implementation("org.jsoup:jsoup:1.24.1")
    testImplementation("junit:junit:4.13.2")
}

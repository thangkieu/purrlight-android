import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// CI unpacks Purrlight's signing key from GitHub secrets and points here to it (see docs/releasing.md).
// Without it, builds use your computer's own debug key and won't install over a published Purrlight.
val signingKeystore: String? = System.getenv("SIGNING_KEYSTORE_FILE")?.takeIf { it.isNotBlank() }

android {
    namespace = "com.thangkieu.purrlight"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.thangkieu.purrlight"
        minSdk = 26
        targetSdk = 36
        // The Build workflow's run number, so it always goes up. Moving releases to another workflow file would restart it at 1.
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        // A version tag builds that exact version (v1.4.0 -> 1.4.0, v1.4.0-beta.1 -> 1.4.0-beta.1); other builds are dev.<run number>.
        versionName = System.getenv("GITHUB_REF_NAME")
            ?.takeIf { it.matches(Regex("v\\d+\\.\\d+\\.\\d+(-[0-9A-Za-z.-]+)?")) }?.removePrefix("v")
            ?: ("dev." + (System.getenv("GITHUB_RUN_NUMBER") ?: "0"))
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Every published build uses the same key, so each one installs over the last.
    // Its SHA-1 is also what Google Cloud checks for Drive backups (see README).
    val appSigning = if (signingKeystore != null) {
        signingConfigs.create("purrlight") {
            storeFile = file(signingKeystore)
            storePassword = System.getenv("SIGNING_KEYSTORE_PASSWORD")
            keyAlias = "purrlight"
            keyPassword = System.getenv("SIGNING_KEYSTORE_PASSWORD")
        }
    } else {
        signingConfigs.getByName("debug")
    }

    // The stand-in for Google Drive, used by both the unit tests and the device tests.
    sourceSets {
        getByName("test").java.srcDir("src/sharedTest/java")
        getByName("androidTest").java.srcDir("src/sharedTest/java")
    }

    buildTypes {
        debug {
            signingConfig = appSigning
        }
        release {
            // Removes unused code and pictures. The libraries bring their own keep rules.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = appSigning
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.core)
    implementation(libs.compose.animation)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    implementation(libs.glance.appwidget)
    implementation(libs.glance.material3)
    implementation(libs.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.play.services.auth)

    testImplementation(libs.junit)
    testImplementation("org.json:json:20240303")
    androidTestImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
}

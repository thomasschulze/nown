plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.nown.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.nown.app"
        minSdk = 26
        targetSdk = 37
        versionCode = 23
        versionName = "1.18"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Release signing uses the upload keystore when these variables are set.
    // Without them (CI, local builds) the minified release is signed with the
    // debug key so it can be installed for device smoke tests. Play rejects
    // debug-signed uploads, so such a build can never be published by accident.
    val releaseKeystore = providers.environmentVariable("NOWN_KEYSTORE_FILE").orNull
    // CI otherwise creates a new debug key on every run, so a test APK could
    // never be installed over the previous one. A stable test key (provided by
    // CI from a secret) replaces the debug key; it is not the upload key.
    val testKeystore = providers.environmentVariable("NOWN_TEST_KEYSTORE_FILE").orNull
    signingConfigs {
        if (testKeystore != null) {
            getByName("debug") {
                storeFile = file(testKeystore)
                storePassword = providers.environmentVariable("NOWN_TEST_KEYSTORE_PASSWORD").get()
                // The README creates the key with this alias; override only if yours differs.
                keyAlias = providers.environmentVariable("NOWN_TEST_KEY_ALIAS").orElse("nown-test").get()
                keyPassword = providers.environmentVariable("NOWN_TEST_KEYSTORE_PASSWORD").get()
            }
        }
        if (releaseKeystore != null) {
            create("release") {
                storeFile = file(releaseKeystore)
                storePassword = providers.environmentVariable("NOWN_KEYSTORE_PASSWORD").get()
                keyAlias = providers.environmentVariable("NOWN_KEY_ALIAS").get()
                keyPassword = providers.environmentVariable("NOWN_KEY_PASSWORD").get()
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        // Compose UI tests run on the JVM with Robolectric and need the app's
        // resources (strings, drawables, merged manifest).
        unitTests.isIncludeAndroidResources = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)
    testImplementation(libs.junit)
    testImplementation(composeBom)
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.robolectric)
    androidTestImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.ext.junit)
    // Declares the empty activity that Compose UI tests host their content in.
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

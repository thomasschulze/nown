import com.android.build.api.artifact.SingleArtifact
import javax.xml.parsers.DocumentBuilderFactory
import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import org.gradle.api.tasks.testing.logging.TestLogEvent
import org.w3c.dom.Element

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
        // Robolectric loads its native runtime with System.load; newer JDKs warn
        // about that unless native access is granted to unnamed modules.
        unitTests.all {
            it.jvmArgs("--enable-native-access=ALL-UNNAMED")
            // Gradle only prints "There were failing tests" and a link to a local
            // HTML report. CI logs (and the excerpt the Gitea-to-GitHub bridge
            // forwards) need the failing test, its assertion and the stack trace.
            it.testLogging {
                events(TestLogEvent.FAILED)
                exceptionFormat = TestExceptionFormat.FULL
            }
        }
    }

    lint {
        // Lint is clean; keep it that way. New warnings fail lintDebug and the
        // release build's lintVital check instead of piling up unnoticed.
        warningsAsErrors = true
        abortOnError = true
        // These checks look up the newest Gradle, AGP and library releases online,
        // so their result changes whenever something is published, not when the
        // code changes. They stay in the report but never fail the build;
        // version bumps are deliberate changes.
        informational += setOf("AndroidGradlePluginVersion", "GradleDependency", "NewerVersionAvailable")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        // The build has no Kotlin warnings; new ones fail compilation, in app,
        // unit-test and instrumented-test code alike.
        allWarningsAsErrors.set(true)
    }
}

// Hard rule 8: Nown stays offline. ProjectRulesTest checks the source manifests;
// this checks the merged manifest of every variant, so a library that brings in
// INTERNET through manifest merging fails the build as well.
abstract class VerifyNoNetworkPermission : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val mergedManifest: RegularFileProperty

    @get:OutputFile
    abstract val verifiedManifest: RegularFileProperty

    @get:Input
    abstract val variantName: Property<String>

    @TaskAction
    fun verify() {
        val manifest = mergedManifest.get().asFile
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(manifest)
        val declared = listOf("uses-permission", "uses-permission-sdk-23").flatMap { tag ->
            val nodes = document.getElementsByTagName(tag)
            (0 until nodes.length).map { (nodes.item(it) as Element).getAttribute("android:name") }
        }
        if (NETWORK_PERMISSION in declared) {
            val variant = variantName.get()
            throw GradleException(
                "The merged manifest of '$variant' requests $NETWORK_PERMISSION, but Nown stays " +
                    "offline (CLAUDE.md hard rule 8). See " +
                    "app/build/outputs/logs/manifest-merger-$variant-report.txt for the library that adds it, " +
                    "and remove it with tools:node=\"remove\" or drop the dependency.",
            )
        }
        manifest.copyTo(verifiedManifest.get().asFile, overwrite = true)
    }

    private companion object {
        const val NETWORK_PERMISSION = "android.permission.INTERNET"
    }
}

androidComponents {
    onVariants { variant ->
        val verify = tasks.register<VerifyNoNetworkPermission>(
            "verify${variant.name.replaceFirstChar { it.uppercase() }}NoNetworkPermission",
        ) {
            variantName.set(variant.name)
        }
        variant.artifacts.use(verify)
            .wiredWithFiles(VerifyNoNetworkPermission::mergedManifest, VerifyNoNetworkPermission::verifiedManifest)
            .toTransform(SingleArtifact.MERGED_MANIFEST)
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

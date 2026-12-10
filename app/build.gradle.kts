plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.txspot.android"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.txspot.android"
        minSdk = 29
        targetSdk = 35
        versionCode = 150
        versionName = "1.1.41"
        // v1.1.40: thirteen languages ship now; only these
        // are packaged, the rest are stripped by aapt.
        // Region variants must be listed explicitly:
        // resConfigs("zh") alone does NOT keep zh-rCN
        // or zh-rTW — the first 1.1.39 build shipped
        // without any Chinese region resources.
        resConfigs("en", "zh", "zh-rCN", "zh-rTW", "ja", "ko", "fr", "de", "es", "pt", "ru", "ar", "hi", "it", "nl", "pl", "tr", "vi", "in")
    }

    // Pinned signing for every build: the keystore committed at
    // tools/test-signing.keystore is a throwaway TEST key (alias
    // "tuxuntest", shared with TuxunQR / TuxunChat / TuxunLED).
    // Pinning it explicitly means every CI build is signed with
    // the same certificate, so versions can always be installed
    // over each other. The CI workflow asserts the built APK's
    // certificate SHA-256 against this key's fingerprint.
    signingConfigs {
        create("testPin") {
            storeFile = rootProject.file("tools/test-signing.keystore")
            storePassword = "tuxunqr"
            keyAlias = "tuxuntest"
            keyPassword = "tuxunqr"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("testPin")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("testPin")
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
        // v1.0.35: AGP 8 made aidl default to false; without
        // this the .aidl files are silently ignored and no
        // Stub is generated (IAppOpsService for the Shizuku
        // UserService).
        aidl = true
    }
    packaging {
        resources {
            excludes += "DebugProbesKt.bin"
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.09.00")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    // Float ball: its ComposeView needs view-tree owners of its own.
    // They live in the -ktx artifacts; the transitive copies that
    // come with activity-compose are implementation-scoped, so the
    // app cannot see them without these direct dependencies.
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.7")
    implementation("androidx.savedstate:savedstate-ktx:1.2.1")
    // App lock fingerprint: BiometricPrompt needs a FragmentActivity host.
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    // Map: OpenStreetMap via osmdroid (no key, no account).
    // 6.1.20 is the latest release (Aug 2024).
    implementation("org.osmdroid:osmdroid-android:6.1.20")
    // Audit-page Shizuku gate (v1.0.34 F2): the audit page
    // opens only with Shizuku. MIT-licensed, Maven Central,
    // 13.1.5 is the latest client artifact (Sep 2023).
    // The provider artifact carries the ShizukuProvider
    // content provider that discovers the Shizuku binder.
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")

    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
    // Real org.json on the unit-test classpath: the android.jar copy
    // is a stub that throws on every call, so without this the
    // parseSearchResults tests fail with "Stub!".
    testImplementation("org.json:json:20240303")
}

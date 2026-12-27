plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "io.github.karlagathon.signumpdf"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.github.karlagathon.signumpdf"
        minSdk = 26
        targetSdk = 35
        versionCode = 175
        versionName = "1.8.0"
        buildConfigField("boolean", "DIAGNOSTICS_INVITE", (project.findProperty("signumDiagnosticsInvite") == "true").toString())
        // 1.2.3 Smart Update: a public HTTPS manifest chosen by the owner (no token, no source code); empty = not set up
        // 1.2.6 (owner decision 07.12.2026): Stable channel in the public update repo (manifest + signed APK only,
        // the source repo stays private); a build property can still point a test build to an isolated channel
        val updateUrl = (project.findProperty("signumUpdateUrl") as String?)?.takeIf { it.startsWith("https://") }
            ?: "https://raw.githubusercontent.com/KarlAgathon/SignumPDF-updates/main/stable.json"
        buildConfigField("String", "UPDATE_MANIFEST_URL", "\"$updateUrl\"")
        // the only certificate an update may be signed with (the SIGNUM release key)
        buildConfigField("String", "RELEASE_CERT_SHA256", "\"c62672aa3282d152ccdc62426bce3e01822f7ed0a68ce8ee831bf7baf600929b\"")
        manifestPlaceholders["appLabel"] = "@string/app_name"
        manifestPlaceholders["appIcon"] = "@mipmap/ic_launcher"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Independent SIGNUM release key (PKCS12, alias "signum"). CI decodes secret SIGNUM_KEYSTORE_B64 into
    // app/signum-release.p12 and passes SIGNUM_KEY_PASSWORD via the environment. Never committed (.gitignore),
    // never printed. No LEAD / PRETORIAN credentials are used.
    val keyPass: String? = System.getenv("SIGNUM_KEY_PASSWORD")?.takeIf { it.isNotEmpty() }
    val keyFile = file("signum-release.p12")
    val hasReleaseKey = keyPass != null && keyFile.exists()
    signingConfigs {
        if (hasReleaseKey) {
            create("signum") {
                storeFile = keyFile
                storeType = "PKCS12"
                storePassword = keyPass
                keyAlias = "signum"
                keyPassword = keyPass
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }
    buildTypes {
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            isDebuggable = false
            // 1.7.8 (owner 26.12.2026): -PsignumBeta=true is an app of its own ("Signum Beta", own data, no updates) that stands
            // beside the released one. Tags are always built without it.
            if (providers.gradleProperty("signumBeta").orNull == "true") {
                applicationIdSuffix = ".proba"
                versionNameSuffix = "-PROBA3"
                manifestPlaceholders["appLabel"] = "Signum Proba"
                manifestPlaceholders["appIcon"] = "@mipmap/ic_launcher_beta"
            }
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Without the owner key the build is signed with the debug key and labelled TEST by CI, never Stable.
            signingConfig = if (hasReleaseKey) signingConfigs.getByName("signum") else signingConfigs.getByName("debug")
            buildConfigField("boolean", "OWNER_SIGNED", hasReleaseKey.toString())
            buildConfigField("boolean", "SCAN_BASE_EXPERIMENT", "false")
            // beta.23: owner-only betas are arm64 only (his phone), so the APK stays under the 400 MB delivery limit
            if (providers.gradleProperty("signumArm64Only").orNull == "true") ndk.abiFilters.add("arm64-v8a")
            // 1.4.4 (owner 17.12.2026): one APK per processor type instead of one 436 MB APK with emulator (x86)
            // libraries nobody's phone needs: -PsignumAbi=arm64-v8a (≈155 MB) or -PsignumAbi=armeabi-v7a
            providers.gradleProperty("signumAbi").orNull?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }
                ?.forEach { ndk.abiFilters.add(it) }
        }
        getByName("debug") {
            applicationIdSuffix = ".debug"
            if (providers.gradleProperty("signumEmulatorTarget").orNull == "true") {
                ndk.abiFilters.add("x86_64")
            }
            buildConfigField("boolean", "OWNER_SIGNED", "false")
            buildConfigField("boolean", "SCAN_BASE_EXPERIMENT", (project.findProperty("signumScanBase") == "true").toString())
        }
    }
    // A private debug build can use locally authorised offline weights without shipping them in release artifacts.
    providers.gradleProperty("privateScanModelAssetsDir").orNull?.let { assetsPath ->
        sourceSets.getByName("debug").assets.srcDir(file(assetsPath))
    }
    providers.gradleProperty("signumOfflineModelAssetsDir").orNull?.let { assetsPath ->
        val offlineAssets = file(assetsPath)
        sourceSets.getByName("release").assets.srcDir(offlineAssets)
        sourceSets.getByName("androidTest").assets.srcDir(offlineAssets)
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
    packaging { resources { excludes += setOf("META-INF/DEPENDENCIES", "META-INF/LICENSE*", "META-INF/NOTICE*", "META-INF/versions/9/OSGI-INF/MANIFEST.MF") } }
    lint { abortOnError = false; checkReleaseBuilds = true }
    testOptions { unitTests.isReturnDefaultValues = true; unitTests.isIncludeAndroidResources = true }
}


dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.06.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.fragment:fragment-ktx:1.8.5")
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.8.1")
    implementation("com.google.android.gms:play-services-mlkit-document-scanner:16.0.0-beta1")
    implementation("androidx.biometric:biometric:1.1.0")
    // PDF engine: PdfBox-Android (Apache-2.0) for parsing, content-stream editing, forms, encryption, writing.
    implementation("com.tom-roush:pdfbox-android:2.0.27.0")
    // Offline OCR: ML Kit text recognition, Latin script, model bundled in the APK (no download).
    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation(files("libs/tesseract4android-4.9.0.aar"))
    // Smart document scanner (live edge detection, auto-capture) provided on the phone by Google Play services;
    // the app falls back to the camera app + its own edge detection when it is not available.
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    // Own scanner camera (live preview, edge detection, modes)
    implementation("org.opencv:opencv:4.13.0") {
        // Kotlin 2.x already includes the JDK 8 standard library.
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib-jdk8")
    }
    implementation("com.google.ai.edge.litert:litert:1.4.1")
    // 1.5.9: reads QR codes on the phone (Apache-2.0)
    implementation("com.google.zxing:core:3.5.3")
    // 1.3.7 beta.23: ONNX Runtime (MIT) for the DocAligner corner model (OpenCV DNN cannot load its Einsum layers)
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.22.0")
    val camerax = "1.4.1"
    implementation("androidx.camera:camera-core:$camerax")
    implementation("androidx.camera:camera-camera2:$camerax")
    implementation("androidx.camera:camera-lifecycle:$camerax")
    implementation("androidx.camera:camera-view:$camerax")
    // Offline translation of selected text (language packs are downloaded once, on request)
    implementation("com.google.mlkit:translate:17.0.3")
    // On-device AI summary (Gemini Nano via AICore) where the phone supports it
    implementation("com.google.mlkit:genai-summarization:1.0.0-beta1")
    // Certificate-based PDF signatures (CMS / PKCS#7) and their verification
    implementation("org.bouncycastle:bcprov-jdk15to18:1.80")
    implementation("org.bouncycastle:bcpkix-jdk15to18:1.80")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation(composeBom)
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test:rules:1.6.1")
    androidTestImplementation("androidx.test.uiautomator:uiautomator:2.3.0")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.test:core:1.6.1")
}

tasks.withType<Test>().configureEach {
    testLogging {
        events("passed", "failed", "skipped")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        showStackTraces = true
    }
}

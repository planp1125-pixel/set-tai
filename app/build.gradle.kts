import java.net.URI

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.combo.monkeycompanion"
    buildToolsVersion = "37.0.0"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }
    defaultConfig {
        applicationId = "com.planplabs.poppal"
        minSdk = 26
        targetSdk = 36   // v10.131 Android 16: Google Play needs it for every new app since 31 August 2026
        versionCode = 399
        versionName = "10.131.1"
        val visitServer = providers.gradleProperty("settaiVisitServer").orElse("").get()
        val serverLiteral = visitServer.replace("\\", "\\\\").replace("\"", "\\\"")
        buildConfigField("String", "FRIEND_VISIT_SERVER", "\"$serverLiteral\"")
        // v10.56 Sign in with Google: the OAuth *web* client ID (Google Cloud console); empty = button hidden
        val googleClient = providers.gradleProperty("settaiGoogleClientId").orElse("").get().trim()
        require(googleClient.isEmpty() || Regex("[A-Za-z0-9._-]+").matches(googleClient)) { "settaiGoogleClientId looks wrong" }
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"$googleClient\"")
        // v10.95.3: likeness test builds draw why each photo got its moustache, beard and glasses
        buildConfigField("boolean", "LIKENESS_DEBUG", providers.gradleProperty("settaiLikenessDebug").isPresent.toString())
        manifestPlaceholders["settaiVisitHost"] = runCatching {
            URI.create(visitServer.trim()).takeIf { it.scheme == "https" }?.host
        }.getOrNull() ?: "unconfigured.invalid"
        manifestPlaceholders["settaiAppLabel"] = "@string/app_name"
        ndk {
            abiFilters += listOf("arm64-v8a")
            // Likeness score CI runs the photo pipeline on an x86_64 emulator; shipped builds stay arm64 only.
            if (providers.gradleProperty("settaiEmulatorAbi").isPresent) abiFilters += listOf("x86_64")
        }
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    signingConfigs {
        // CI: keystore decoded from repo secrets. Local builds: unchanged (box debug keystore).
        System.getenv("SETTAI_KEYSTORE_PATH")?.takeIf { it.isNotBlank() }?.let { ks ->
            create("ci") {
                storeFile = file(ks)
                storePassword = System.getenv("SETTAI_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("SETTAI_KEY_ALIAS")
                keyPassword = System.getenv("SETTAI_KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        if (providers.gradleProperty("settaiVisitPreview").isPresent) {
            getByName("debug").apply {
                applicationIdSuffix = ".visits"
                manifestPlaceholders["settaiAppLabel"] = "PopPal Visits"
            }
        }
        getByName("release") {
            signingConfig = signingConfigs.findByName("ci") ?: signingConfigs.getByName("debug")
            isMinifyEnabled = false
        }
    }
    flavorDimensions += "distribution"
    productFlavors {
        // v10.39.4: "full" (with the screen agent) is kept only so the old unit tests still run; it is never published.
        create("full") {
            dimension = "distribution"
        }
        // The only build we ship (Google Play): no screen agent, no restricted permissions.
        create("play") {
            dimension = "distribution"
            isDefault = true
        }
    }
    packaging {
        jniLibs { useLegacyPackaging = true }
    }
    // Platform-neutral code (rig, animations, IK climber, mood brain, lines, prompt, action tags,
    // online brains) lives in ../shared and is also compiled by the desktop app.
    sourceSets.getByName("main").kotlin.directories.add("../shared/src/main/kotlin")
    buildFeatures { compose = true; buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

dependencies {
    implementation("androidx.core:core-ktx:1.19.1")
    implementation(platform("androidx.compose:compose-bom:2025.05.01"))
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.google.mlkit:face-detection:16.1.7")
    // v10.61: hair / face-skin / clothes regions for the photo look-alike (model file downloaded by CI)
    // v10.131: 0.10.26 is the first version whose native library works with 16 KB memory pages (Google Play needs that)
    implementation("com.google.mediapipe:tasks-vision:0.10.26")
    // v10.56 Sign in with Google (Credential Manager)
    implementation("androidx.credentials:credentials:1.5.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.5.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
    // v10.121 Phone Number Hint ("Use SIM" on the username screen): no permission, no SMS
    implementation("com.google.android.gms:play-services-auth:21.3.0")
    // play-services-auth (pulled in above) brings an old androidx.fragment; ActivityResult APIs need >= 1.3
    implementation("androidx.fragment:fragment-ktx:1.8.5")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    // v10.119 Share PopPal: the Play Store link carries the inviter's username through the install
    implementation("com.android.installreferrer:installreferrer:2.2")
    implementation("com.google.ai.edge.litertlm:litertlm-android:0.18.1")
    // v10.86: Firebase Cloud Messaging for instant friend-visit wake-up pings
    implementation("com.google.firebase:firebase-messaging:24.1.1")
}

android.testOptions.unitTests.isIncludeAndroidResources = true
android.testOptions.unitTests.all { it.systemProperty("preview.out", "${rootDir}/build/test-out/monkey-preview.png"); it.systemProperty("settai.out", "${rootDir}/build/test-out"); it.systemProperty("settai.root", rootDir.path); it.doFirst { mkdir("${rootDir}/build/test-out") }; it.systemProperty("clip.frames", System.getenv("CLIP_FRAMES") ?: ""); it.systemProperty("golden.record", System.getenv("GOLDEN_RECORD") ?: "") }

dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.17")
    testImplementation("androidx.test:core:1.7.0")
    // v10.115: a plain ComponentActivity in debug builds, so Robolectric can draw the Home / Play previews (HomePlayPreviewTest)
    debugImplementation(platform("androidx.compose:compose-bom:2025.05.01"))
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
}

if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

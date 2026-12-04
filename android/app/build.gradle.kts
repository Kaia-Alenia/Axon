plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.arium.axon"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.arium.axon"
        minSdk = 24
        targetSdk = 36
        versionCode = 11
        versionName = "1.7.8"
    }

    // All debug APKs (local builds and CI) are signed with the same
    // shared debug keystore (android/debug.keystore, the standard
    // Android debug key: alias androiddebugkey / password android).
    // Without this, Gradle generates a fresh ephemeral debug keystore
    // on every CI runner, so every release APK has a different
    // signature and Android refuses to install an update over the
    // previous version ("package conflicts"). With the shared key,
    // updates install cleanly. Users on an APK signed before this
    // change must uninstall once; afterwards updates just work.
    signingConfigs {
        create("sharedDebug") {
            storeFile = rootProject.file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    // Distribution split (Google Play policy): the GitHub/sideloaded build
    // is the debug APK (see .github/workflows/build.yml) and keeps the
    // in-app self-updater; the release bundle goes to Google Play, where
    // self-updates are forbidden, so the updater is compiled out there.
    // The REQUEST_INSTALL_PACKAGES permission follows the same split: it
    // lives only in src/debug/AndroidManifest.xml, not in the main manifest.
    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("sharedDebug")
            // GitHub/sideloaded build: the in-app self-updater stays on.
            buildConfigField("boolean", "SELF_UPDATE_ENABLED", "true")
        }
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Play build: Google Play forbids self-updates
            // (REQUEST_INSTALL_PACKAGES), so the in-app updater is off.
            buildConfigField("boolean", "SELF_UPDATE_ENABLED", "false")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        aidl = false
        buildConfig = true
        shaders = false
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)

    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    
    debugImplementation(libs.androidx.compose.ui.tooling)
    
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)

    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.espresso.core)

    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)

    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.google.mlkit:barcode-scanning:17.2.0")
    implementation("androidx.camera:camera-camera2:1.3.3")
    implementation("androidx.camera:camera-lifecycle:1.3.3")
    implementation("androidx.camera:camera-view:1.3.3")
    implementation("com.github.mwiede:jsch:0.2.17")
}

configurations.all {
    resolutionStrategy {
        force("io.netty:netty-handler:4.1.135.Final")
        force("io.netty:netty-codec-http2:4.1.135.Final")
        force("io.netty:netty-handler-proxy:4.1.135.Final")
        force("org.bouncycastle:bcpkix-jdk18on:1.84")
        force("org.bouncycastle:bcprov-jdk18on:1.84")
        force("com.google.protobuf:protobuf-java:3.25.5")
        force("org.apache.commons:commons-lang3:3.18.0")
        force("org.apache.httpcomponents:httpclient:4.5.13")
    }
}

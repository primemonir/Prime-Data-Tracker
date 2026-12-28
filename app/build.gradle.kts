plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.primemonir.datatracker"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.primemonir.datatracker"
        minSdk = 26
        targetSdk = 37
        versionCode = 4
        versionName = "3.1.0"
    }

    signingConfigs {
        getByName("debug") {
            // v2-এর debug keystore হারিয়ে গেছে (audit-এর ঝুঁকি) — v3 থেকে
            // keystore project-এ সংরক্ষিত, যাতে পরের update-এ signer না বদলায়।
            // Standard debug password, গোপন নয়। Source ZIP-এ keystore যায় না।
            // Keystore repo-তে নেই; থাকলে ব্যবহার হবে, না থাকলে default debug key
            val ks = file("../debug.keystore")
            if (ks.exists()) storeFile = ks
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        release {
            // R8 full mode (gradle.properties) + resource shrinking
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
        debug {
            isMinifyEnabled = false
        }
        create("optimized") {
            initWith(getByName("debug"))
            isDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt")
            )
        }
    }

    buildFeatures {
        compose = true
    }

    lint {
        // Offline repo-তে lint-gradle নেই; lint আলাদা ধাপে চালাতে হবে
        checkReleaseBuilds = false
        abortOnError = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

configurations.all {
    resolutionStrategy {
        // Offline local repo-তে এই version-ই আছে
        force("androidx.navigationevent:navigationevent:1.0.0")
        force("androidx.navigationevent:navigationevent-compose:1.0.0")
    }
}

dependencies {
    // coroutines/lifecycle সরাসরি ব্যবহার না হলেও offline repo-তে version
    // resolution-এর জন্য লাগে (সরালে lifecycle 2.6.1 খোঁজে, cache-এ নেই)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.material3)
    implementation("androidx.compose.material:material-icons-core:1.7.8")
    implementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(libs.junit)
}

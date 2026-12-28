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
        versionCode = 5
        versionName = "1.0.0"
    }

    signingConfigs {
        create("release") {
            // Master keystore repo-র বাইরে; password ফাইল থেকে পড়া হয়,
            // repo/chat/report-এ কখনো নয়। ফাইল না থাকলে release build
            // signing ছাড়া ব্যর্থ হবে — সেটাই সৎ আচরণ।
            val ks = file("../../keystore/prime-master.keystore")
            val pwFile = file("../../keystore/prime-master-password.txt")
            if (ks.exists() && pwFile.exists()) {
                storeFile = ks
                storePassword = pwFile.readText().trim()
                keyAlias = "prime"
                keyPassword = pwFile.readText().trim()
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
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

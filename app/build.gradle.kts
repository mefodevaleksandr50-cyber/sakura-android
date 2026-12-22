plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.sakura.vpn"

    buildFeatures { buildConfig = true }
    compileSdk = 35

    defaultConfig {
        applicationId = "com.sakura.vpn"
        minSdk = 24
        targetSdk = 35
        versionCode = 2
        versionName = "1.1-core-preview"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    // Official sing-box Android native core. Service/platform bridge is a separate integration step.
    implementation("com.github.singbox-libbox:libbox-android:1.14.10")
}
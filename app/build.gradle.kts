plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.chaquo.python")
}
android {
    namespace = "com.zyvora.zpy"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.zyvora.zpy"
        minSdk = 24
        targetSdk = 35
        versionCode = 7
        versionName = "1.0.5"
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64") }
    }
    signingConfigs {
        create("release") {
            val storeFilePath = System.getenv("ANDROID_KEYSTORE_PATH")
            if (!storeFilePath.isNullOrBlank()) {
                storeFile = file(storeFilePath)
                storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("ANDROID_KEY_ALIAS")
                keyPassword = System.getenv("ANDROID_KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        getByName("release") {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = false
        }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
chaquopy {
    defaultConfig {
        version = "3.11"
        pip {
            install("requests")
            install("rich")
            install("colorama")
            install("python-dateutil")
            install("pytz")
            install("six")
            install("packaging")
            install("attrs")
            install("certifi")
            install("charset-normalizer")
            install("idna")
            install("urllib3")
            install("tomli")
            install("tabulate")
            install("tqdm")
            install("beautifulsoup4")
            install("soupsieve")
            install("markdown-it-py")
            install("pygments")
            install("mdurl")
        }
    }
}

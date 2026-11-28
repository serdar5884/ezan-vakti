plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.serdar.ezanvakti"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.serdar.ezanvakti"
        minSdk = 26
        targetSdk = 34
        versionCode = 100 + (System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 0)
        versionName = "1.0." + (System.getenv("GITHUB_RUN_NUMBER") ?: "0")
    }

    signingConfigs {
        create("release") {
            // Yeni imza anahtarı GitHub Secrets'tan gelir (KEYSTORE_B64 → CI'da app/release.jks olarak açılır).
            // Secrets tanımlı değilse eski anahtarla imzalanır (geçiş dönemi).
            val yeni = file("release.jks")
            val sifre = System.getenv("KEYSTORE_PASS")
            if (yeni.exists() && !sifre.isNullOrEmpty()) {
                storeFile = yeni
                storePassword = sifre
                keyAlias = System.getenv("KEY_ALIAS") ?: "ezanvakti"
                keyPassword = sifre
            } else {
                storeFile = file("ezan.jks")
                storePassword = "ezanvakti123"
                keyAlias = "ezan"
                keyPassword = "ezanvakti123"
            }
        }
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("release")
        }
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
        htmlReport = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

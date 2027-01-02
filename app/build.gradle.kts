plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.gms.google-services")
}

android {
    packaging { jniLibs { useLegacyPackaging = true } }
    namespace = "com.serdar.ezanvakti"
    compileSdk = 36

    defaultConfig {
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
            // Yalnız bulut emülatör testi (ekran-test.yml) için: x86_64 de eklenir. Mağaza derlemelerinde yok.
            if (System.getenv("EMULATOR_ABI") == "1") abiFilters += "x86_64"
        }
        applicationId = "com.serdar.ezanvakti"
        minSdk = 26
        targetSdk = 36
        versionCode = 100 + (System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 0)
        versionName = "1.0." + (System.getenv("GITHUB_RUN_NUMBER") ?: "0")
    }

    signingConfigs {
        create("release") {
            // Yeni imza anahtarı GitHub Secrets'tan gelir (KEYSTORE_B64 → CI'da app/release.jks olarak açılır).
            val yeni = file("release.jks")
            val sifre = System.getenv("KEYSTORE_PASS")
            if (yeni.exists() && !sifre.isNullOrEmpty()) {
                storeFile = yeni
                storePassword = sifre
                keyAlias = System.getenv("KEY_ALIAS") ?: "ezanvakti"
                keyPassword = sifre
            }
            // Anahtar yoksa (yerel derleme) release, debug anahtarıyla imzalanır; eski açık anahtar kaldırıldı.
        }
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (file("release.jks").exists() && !System.getenv("KEYSTORE_PASS").isNullOrEmpty())
                signingConfigs.getByName("release") else signingConfigs.getByName("debug")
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

dependencies {
    implementation(platform("com.google.firebase:firebase-bom:33.5.1"))
    implementation("com.google.firebase:firebase-messaging")
    implementation("com.google.mlkit:translate:17.0.3")
    implementation("com.google.android.play:app-update:2.1.0")
    implementation("com.google.android.play:review:2.0.2")
    // Hatim davet sayfasından Play'e gidip kuran kişinin grubunu tanımak için (KurulumBaglantisi.kt)
    implementation("com.android.installreferrer:installreferrer:2.2")
    // Google ile giriş (Credential Manager)
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
    // Kur'an'a özel model için yalnız gereken işlemlerle derlenmiş küçük ONNX Runtime (bkz. ort/ ve ort-kucuk.yml)
    implementation(files("libs/onnxruntime-kucuk.aar"))
}

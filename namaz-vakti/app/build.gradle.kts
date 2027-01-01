import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// İmza anahtarı depoda tutulmaz; ortam değişkenleriyle verilir (bkz. README).
val keystorePath: String? = System.getenv("NAMAZ_KEYSTORE_FILE")
val code = (System.getenv("NAMAZ_VERSION_CODE") ?: "1").toInt()

android {
    namespace = "com.onurbahtiyar.namazvakti"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.onurbahtiyar.namazvakti"
        minSdk = 26
        targetSdk = 36
        versionCode = code
        versionName = "1.$code"
        buildConfigField(
            "String", "RELEASE_BASE",
            "\"https://github.com/onurbahtiyar/onurbahtiyar/releases/download/namaz-vakti/\"",
        )
    }

    signingConfigs {
        if (keystorePath != null) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("NAMAZ_KEYSTORE_PASSWORD")
                keyAlias = "namazvakti"
                keyPassword = System.getenv("NAMAZ_KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("release")
        }
        // ci/telefon_testi.py için: yayınlananla aynı kod, ama güncellemeyi yerel sunucudan alır.
        create("deneme") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            buildConfigField("String", "RELEASE_BASE", "\"http://10.0.2.2:8099/\"")
        }
    }

    buildFeatures { buildConfig = true }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions { unitTests.isIncludeAndroidResources = true }
}

kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }

dependencies {
    implementation("com.batoulapps.adhan:adhan:1.2.1")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.16.1")
}

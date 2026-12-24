plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.noel.ceremonie"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.noel.ceremonie"
        minSdk = 23
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
        buildConfigField("String", "BUILD_ID", "\"" + (System.getenv("GITHUB_RUN_NUMBER") ?: "local") + "\"")
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { buildConfig = true }
    signingConfigs {
        create("noel") {
            storeFile = file("noel.keystore"); storePassword = "polohome"
            keyAlias = "polo"; keyPassword = "polohome"
        }
    }
    buildTypes {
        getByName("debug") { signingConfig = signingConfigs.getByName("noel") }
    }
}
dependencies {}

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
val buildNum = (System.getenv("BUILD_NUM") ?: "1").toInt()
android {
    namespace = "br.mev.fone"
    compileSdk = 35
    defaultConfig {
        applicationId = "br.mev.fone"
        minSdk = 29
        targetSdk = 35
        versionCode = buildNum
        versionName = "1.$buildNum"
    }
    buildTypes { release { isMinifyEnabled = false } }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

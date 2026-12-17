plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
val buildNum = (System.getenv("BUILD_NUM") ?: "1").toInt()
android {
    namespace = "br.mev.casca"
    compileSdk = 35
    defaultConfig {
        minSdk = 29
        targetSdk = 35
        versionCode = buildNum
        versionName = "1.$buildNum"
    }
    flavorDimensions += "app"
    productFlavors {
        create("ar") { applicationId = "br.mev.casca.ar"; minSdk = 31 }   // widget animado usa CompoundButton/Switch em RemoteViews (API 31+)
        create("cam") { applicationId = "br.mev.casca.camera" }
        create("caixa") { applicationId = "br.mev.casca.caixa" }
        create("pc") { applicationId = "br.mev.casca.pc" }
        create("ia") { applicationId = "br.mev.casca.ia" }   // IA local: pagina dentro do APK (assets), sem servidor
        create("mapa") { applicationId = "br.mev.casca.mapa" }   // Equipe Brian: vitrine da equipe, pagina dentro do APK
    }
    buildTypes { release { isMinifyEnabled = false } }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

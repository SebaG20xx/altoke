import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "cl.sebag20xx.altoke"
    compileSdk = 37

    defaultConfig {
        applicationId = "cl.sebag20xx.altoke"
        minSdk = 26
        // 36 cumple el mínimo de Play (desde el 31-08-2026). Con 37 Play exigirá el botón de ubicación
        // del sistema (desde el 27-01-2027); subir cuando se implemente.
        targetSdk = 36
        versionCode = 6
        versionName = "0.4.0"
    }

    // Llave de subida a Play: se lee de keystore.properties (fuera de git). Sin ese archivo,
    // la versión release se firma con la llave de debug solo para instalarla en el teléfono.
    val firma = rootProject.file("keystore.properties").takeIf { it.exists() }?.let { f ->
        Properties().apply { f.inputStream().use { load(it) } }
    }
    signingConfigs {
        if (firma != null) create("subida") {
            storeFile = rootProject.file(firma.getProperty("storeFile"))
            storePassword = firma.getProperty("storePassword")
            keyAlias = firma.getProperty("keyAlias")
            keyPassword = firma.getProperty("keyPassword")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (firma != null) signingConfigs.getByName("subida") else signingConfigs.getByName("debug")
        }
        // Solo para las capturas de Play: trenes simulados, se instala aparte (cl.sebag20xx.altoke.demo).
        create("demo") {
            initWith(getByName("release"))
            applicationIdSuffix = ".demo"
            signingConfig = signingConfigs.getByName("debug")
            buildConfigField("boolean", "DEMO", "true")
            matchingFallbacks += "release"
        }
    }
    defaultConfig.buildConfigField("boolean", "DEMO", "false")

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(project(":shared"))
    val composeBom = platform("androidx.compose:compose-bom:2026.06.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.core:core-ktx:1.19.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("androidx.glance:glance-appwidget:1.1.1")
    // Glance trae WorkManager 2.7, cuya base de datos (Room) R8 deja inservible: la app se caía al abrir.
    implementation("androidx.work:work-runtime-ktx:2.10.0")
}

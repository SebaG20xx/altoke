/**
 * Código común Android/iOS: datos (API del Merval), ViewModel y pantallas en Compose Multiplatform.
 * Lo propio de cada sistema (ubicación, permisos, preferencias, botón atrás) va en androidMain/iosMain.
 * Los targets iOS solo compilan en un Mac con Xcode; en Windows Gradle los omite con un aviso.
 */
plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.kotlin.multiplatform.library")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
}

kotlin {
    android {
        namespace = "cl.sebag20xx.altoke.shared"
        compileSdk = 37
        minSdk = 26
        androidResources.enable = true
    }

    listOf(iosArm64(), iosSimulatorArm64()).forEach {
        it.binaries.framework {
            baseName = "AlTokeShared"
            isStatic = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation("org.jetbrains.compose.runtime:runtime:1.13.0")
            implementation("org.jetbrains.compose.foundation:foundation:1.13.0")
            implementation("org.jetbrains.compose.material3:material3:1.13.0")
            implementation("org.jetbrains.compose.ui:ui:1.13.0")
            implementation("org.jetbrains.compose.components:components-resources:1.13.0")
            implementation("org.jetbrains.androidx.lifecycle:lifecycle-viewmodel-compose:2.11.0")
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")
            implementation("org.jetbrains.kotlinx:kotlinx-datetime:0.8.0")
            implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
            implementation("io.ktor:ktor-client-core:3.6.2")
        }
        androidMain.dependencies {
            implementation("io.ktor:ktor-client-android:3.6.2")
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
            implementation("androidx.activity:activity-compose:1.13.0")
            implementation("androidx.core:core-ktx:1.19.0")
        }
        iosMain.dependencies {
            implementation("org.jetbrains.androidx.lifecycle:lifecycle-runtime-compose:2.11.0")
            implementation("io.ktor:ktor-client-darwin:3.6.2")
        }
    }
}

compose.resources {
    packageOfResClass = "cl.sebag20xx.altoke.recursos"
    publicResClass = false
}

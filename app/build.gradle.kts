plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.polatae.schedulewidget"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.polatae.schedulewidget"
        minSdk = 26
        targetSdk = 34
        versionCode = 4
        versionName = "3.1"
        setProperty("archivesBaseName", "ScheduleWidget-v$versionName")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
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
    implementation("androidx.core:core-ktx:1.12.0")
}

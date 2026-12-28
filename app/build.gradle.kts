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
        versionCode = 14
        versionName = "5.3"
        setProperty("archivesBaseName", "ScheduleWidget-v$versionName")
    }

    signingConfigs {
        create("persistentDebug") {
            storeFile = file("persistent-debug.jks")
            storePassword = "polatae_schedule_password"
            keyAlias = "polatae_key"
            keyPassword = "polatae_schedule_password"
        }
    }

    buildTypes {
        getByName("debug") {
            signingConfig = signingConfigs.getByName("persistentDebug")
        }
        getByName("release") {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("persistentDebug")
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

plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.wzbx.cinetrack.companion"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.wzbx.cinetrack.companion"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.work.runtime.ktx)
}

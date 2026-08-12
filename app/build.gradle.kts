plugins {
    id("com.android.application")
}

// OneDriveが旧ビルド出力をロックする場合を避けるため、Java版は専用出力先を使う。
layout.buildDirectory.set(rootProject.layout.projectDirectory.dir("java-build/app"))

android {
    namespace = "jp.example.bingomachine"
    compileSdk = 35

    defaultConfig {
        applicationId = "jp.example.bingomachine"
        minSdk = 23
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    buildFeatures { buildConfig = false }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}

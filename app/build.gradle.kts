plugins {
    id("com.android.application") version "9.4.1"
}

android {
    namespace = "com.codedtx.livecaptions"
    compileSdk = 37
    defaultConfig {
        applicationId = "com.huzibeer.smartcaptions"
        minSdk = 29
        targetSdk = 35
        versionCode = 8
        versionName = "1.7"
        ndk { abiFilters += "armeabi-v7a" }
    }
    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    testBuildType = "release"
    packaging.jniLibs.excludes += "lib/x86/*"
    androidResources { noCompress += "onnx" }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(files("libs/sherpa-onnx-2.0.4.aar"))
    testImplementation("org.json:json:20240303")
    testImplementation("junit:junit:4.13.2")
}

plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

android {
    namespace = "com.motionplay.alpha"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.motionplay.alpha"
        minSdk = 26
        targetSdk = 34
        versionCode = 20
        versionName = "2.0-alpha"
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    buildToolsVersion = "35.0.0"
    androidResources { noCompress += "task" }
}
dependencies {
    implementation("androidx.activity:activity-ktx:1.9.3")
    implementation("androidx.camera:camera-camera2:1.4.1")
    implementation("androidx.camera:camera-lifecycle:1.4.1")
    implementation("androidx.camera:camera-view:1.4.1")
    implementation("com.google.mediapipe:tasks-vision:0.10.21")
    testImplementation("junit:junit:4.13.2")
}

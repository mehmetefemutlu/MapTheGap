plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Telefon için yalnız arm64. x86_64 emülatörde denemek için: ./gradlew assembleYoloDebug -Pabi=x86_64
val abi = providers.gradleProperty("abi").getOrElse("arm64-v8a")
// 1.32.0 arm64 kitaplığı yüklenirken çöküyor (Android 17 emülatörünün ARM çevirisinde; gerçek telefonda denenmedi) ve iki kat büyük.
val ort = "1.23.0"

android {
    namespace = "com.mapthegap.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.mapthegap.app"
        minSdk = 26
        targetSdk = 34
        ndk { abiFilters += abi }
    }
    // yolo: Model2_ExpC/best.pt (YOLO11m). Çok görevli modelin çeşidi (RoadNetEngine) bu depoda yok; model dosyaları paylaşılmadı
    flavorDimensions += "model"
    productFlavors {
        create("yolo") {
            isDefault = true
            applicationIdSuffix = ".yolo"
            versionCode = 3
            versionName = "0.3"
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { viewBinding = true; buildConfig = true }
    // ORT'nin .so dosyası APK içinde sıkıştırılır (kurulurken açılır): indirilen APK küçülür
    packaging { jniLibs { useLegacyPackaging = true } }
    testOptions { unitTests.all { it.maxHeapSize = "2g" } }
}

dependencies {
    implementation("com.microsoft.onnxruntime:onnxruntime-android:$ort")
    val camerax = "1.4.0"
    implementation("androidx.camera:camera-core:$camerax")
    implementation("androidx.camera:camera-camera2:$camerax")
    implementation("androidx.camera:camera-lifecycle:$camerax")
    implementation("androidx.camera:camera-view:$camerax")
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    implementation("androidx.activity:activity:1.9.3")
    implementation("androidx.core:core:1.13.0")                // FileProvider

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")               // android.jar'daki org.json yalnız taslaktır
    testImplementation("com.microsoft.onnxruntime:onnxruntime:$ort") // masaüstü yerel kütüphanesi
}

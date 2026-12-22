plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Telefon için yalnız arm64. x86_64 emülatörde denemek için: ./gradlew assembleFusionDebug -Pabi=x86_64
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
    // yolo: yalnız Model2_ExpC/best.pt (YOLO11m), 0.3. fusion: hasar kutuları ondan; şerit, levha, çatlak maskesi, bayrak ve yol kalitesi çok görevli modelden, 0.4
    flavorDimensions += "model"
    productFlavors {
        create("yolo") {
            applicationIdSuffix = ".yolo"
            versionCode = 3
            versionName = "0.3"
        }
        create("fusion") {
            isDefault = true
            applicationIdSuffix = ".fusion"
            versionCode = 4
            versionName = "0.4"
        }
    }
    sourceSets["fusion"].assets.srcDirs("src/roadnet/assets", "src/yolo/assets")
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
    implementation("org.osmdroid:osmdroid-android:6.1.20")     // Harita sekmesi, OpenStreetMap karoları

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")               // android.jar'daki org.json yalnız taslaktır
    testImplementation("com.microsoft.onnxruntime:onnxruntime:$ort") // masaüstü yerel kütüphanesi
}

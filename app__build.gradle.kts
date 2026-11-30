plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.basira.assistant"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.basira.assistant"
        minSdk = 26
        targetSdk = 34
        versionCode = 6
        versionName = "2.2"
    }

    // Fixed key so every build can be installed over the previous one.
    // For personal sideloading only; use a private key if you ever publish on Google Play.
    signingConfigs {
        create("basira") {
            storeFile = file("basira.jks")
            storeType = "pkcs12"
            storePassword = "basira-sideload"
            keyAlias = "basira"
            keyPassword = "basira-sideload"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("basira")
        }
        debug {
            signingConfig = signingConfigs.getByName("basira")
        }
    }
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    // The detector model must stay uncompressed inside the APK.
    androidResources {
        noCompress.add("tflite")
        noCompress.add("onnx")
    }
}

// The two vision models (about 20 MB in total) are downloaded once at build time and bundled in the app.
// If a download fails the build still succeeds and the app simply works without that model.
val modelFiles = mapOf(
    "efficientdet_lite0.tflite" to "https://storage.googleapis.com/mediapipe-models/object_detector/efficientdet_lite0/float16/1/efficientdet_lite0.tflite",
    "efficientnet_lite0.tflite" to "https://storage.googleapis.com/mediapipe-models/image_classifier/efficientnet_lite0/float32/1/efficientnet_lite0.tflite"
)
val assetsDir = layout.projectDirectory.dir("src/main/assets").asFile
val downloadDetectorModel = tasks.register("downloadDetectorModel") {
    for (name in modelFiles.keys) {
        outputs.file(File(assetsDir, name))
    }
    doLast {
        assetsDir.mkdirs()
        for ((name, link) in modelFiles) {
            val target = File(assetsDir, name)
            if (target.exists() && target.length() > 500_000L) continue
            try {
                val conn = java.net.URL(link).openConnection()
                conn.connectTimeout = 20000
                conn.readTimeout = 60000
                conn.getInputStream().use { input ->
                    target.outputStream().use { out -> input.copyTo(out) }
                }
            } catch (e: Exception) {
                target.delete()
                logger.warn("WARNING: could not download " + name + ": " + e.message)
            }
        }
    }
}
tasks.configureEach {
    if (name.startsWith("merge") && name.endsWith("Assets")) {
        dependsOn(downloadDetectorModel)
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    val camerax = "1.3.4"
    implementation("androidx.camera:camera-core:$camerax")
    implementation("androidx.camera:camera-camera2:$camerax")
    implementation("androidx.camera:camera-lifecycle:$camerax")
    implementation("androidx.camera:camera-view:$camerax")

    // On-device image understanding. The models are bundled in the app: no API key, no account,
    // and it works without internet.
    implementation("com.google.mlkit:image-labeling:17.0.9")
    implementation("com.google.mlkit:object-detection:17.0.2")
    implementation("com.google.mlkit:text-recognition:16.0.1")

    // Real object detector (person, car, bus, bicycle, chair, dog...). Model file: see downloadDetectorModel above.
    implementation("com.google.mediapipe:tasks-vision:0.10.14")

    // Large detector (Open Images, 601 classes) through ONNX Runtime. Model file is produced by the build workflow.
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.18.0")

    // Offline translation of any English label into Arabic or French (language packs downloaded once).
    implementation("com.google.mlkit:translate:17.0.3")
}

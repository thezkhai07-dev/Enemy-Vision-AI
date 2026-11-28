import java.net.URL

plugins {
 id("com.android.application")
 id("org.jetbrains.kotlin.android")
}
android {
 namespace = "com.enemyvision.ai"
 compileSdk = 35
 defaultConfig { applicationId = "com.enemyvision.ai"; minSdk = 26; targetSdk = 35; versionCode = 2; versionName = "1.1" }
 buildTypes { release { isMinifyEnabled = false } }
 compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
 kotlinOptions { jvmTarget = "17" }
}

val downloadPersonDetectionModel by tasks.registering {
    val modelFile = layout.projectDirectory.file("src/main/assets/efficientdet-lite0.tflite")
    outputs.file(modelFile)
    doLast {
        val output = modelFile.asFile
        if (!output.exists() || output.length() < 1_000_000L) {
            output.parentFile.mkdirs()
            val url = URL("https://storage.googleapis.com/download.tensorflow.org/models/tflite/task_library/object_detection/android/lite-model_efficientdet_lite0_detection_metadata_1.tflite")
            url.openStream().use { input -> output.outputStream().use { stream -> input.copyTo(stream) } }
            check(output.length() > 1_000_000L) { "TFLite model download was incomplete" }
        }
    }
}
tasks.named("preBuild").configure { dependsOn(downloadPersonDetectionModel) }

dependencies {
 implementation("androidx.core:core-ktx:1.15.0")
 implementation("androidx.documentfile:documentfile:1.0.1")
 implementation("androidx.appcompat:appcompat:1.7.0")
 implementation("org.tensorflow:tensorflow-lite-task-vision:0.4.4")
}

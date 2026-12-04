plugins { id("com.android.library") version "8.13.2" }
android {
 namespace = "androidx.media3.decoder.ffmpeg"
 compileSdk = 36
 defaultConfig { minSdk = 23; consumerProguardFiles("../sources/media3/libraries/decoder_ffmpeg/proguard-rules.txt") }
 sourceSets {
  getByName("main") {
   java.srcDirs("../sources/media3/libraries/decoder_ffmpeg/src/main/java")
   manifest.srcFile("../sources/media3/libraries/decoder_ffmpeg/src/main/AndroidManifest.xml")
  }
 }
 compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
 packaging { jniLibs { useLegacyPackaging = false } }
}
dependencies {
 api("androidx.media3:media3-decoder:1.11.1")
 implementation("androidx.media3:media3-exoplayer:1.11.1")
 implementation("androidx.annotation:annotation:1.9.1")
 compileOnly("org.checkerframework:checker-qual:3.49.2")
}

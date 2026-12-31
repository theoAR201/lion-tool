import java.security.MessageDigest

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "io.github.theoar201.liontool"
    compileSdk = 35
    defaultConfig { applicationId = namespace; minSdk = 26; targetSdk = 35; versionCode = 1; versionName = "0.1.0"
        ndk { abiFilters += "arm64-v8a" }
        buildConfigField("String", "ADB_SHA256", "\"6915225c313d93cc384b36694a776c41bd0824ec0ee13a46779e82bdbe24ce56\"")
        buildConfigField("String", "FASTBOOT_SHA256", "\"94b9c0eff5aa7f8ff6abab0a61dac0f37ed6edd9c69b23a2609966482047aaf9\"")
    }
    // Keys come from CI secrets. Without them, debug uses the default key and release is unsigned.
    signingConfigs {
        System.getenv("DEBUG_KEYSTORE_FILE")?.let { path ->
            getByName("debug") {
                storeFile = file(path); keyAlias = "liontool-debug"
                storePassword = System.getenv("DEBUG_KEYSTORE_PASSWORD"); keyPassword = System.getenv("DEBUG_KEY_PASSWORD")
            }
        }
        System.getenv("RELEASE_KEYSTORE_FILE")?.let { path ->
            create("release") {
                storeFile = file(path); keyAlias = "liontool"
                storePassword = System.getenv("RELEASE_KEYSTORE_PASSWORD"); keyPassword = System.getenv("RELEASE_KEY_PASSWORD")
            }
        }
    }
    buildTypes { release { signingConfig = signingConfigs.findByName("release") } }
    sourceSets["main"].java.srcDirs("../third_party/adb-kt/main/kotlin", "../third_party/fastboot-kt/main/kotlin", "../third_party/dioxamine")
    sourceSets["main"].resources.srcDir("../third_party/adb-kt/main/resources")
    packaging { resources.excludes += "META-INF/versions/**" }
    buildFeatures { compose = true; buildConfig = true }
    packaging { jniLibs { useLegacyPackaging = true; keepDebugSymbols += "**/*.so" } }
    sourceSets["main"].jniLibs.srcDir(layout.buildDirectory.dir("sdk-tools"))
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
// Downloads the pinned upstream release (Apache-2.0) and refuses anything else.
val sdkTools by tasks.registering {
    val out = layout.buildDirectory.dir("sdk-tools/arm64-v8a")
    outputs.dir(out)
    inputs.property("sha256", "f6a4783f86e4edb164df6e5444681f817039f5a75f626299e55904e82795e234")
    doLast {
        val zip = temporaryDir.resolve("tools.zip")
        uri("https://github.com/lzhiyong/android-sdk-tools/releases/download/37.0.0/android-sdk-tools-static-aarch64.zip")
            .toURL().openStream().use { i -> zip.outputStream().use { i.copyTo(it) } }
        val hash = MessageDigest.getInstance("SHA-256").digest(zip.readBytes())
            .joinToString("") { "%02x".format(it) }
        check(hash == inputs.properties["sha256"]) { "SDK tools checksum mismatch: $hash" }
        listOf("adb", "fastboot").forEach { n ->
            copy { from(zipTree(zip).matching { include("**/platform-tools/$n", "platform-tools/$n") }.singleFile)
                into(out); rename { "lib$n.so" } }
        }
    }
}
tasks.named("preBuild") { dependsOn(sdkTools) }
dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    implementation("com.squareup.okio:okio:3.9.1")
    implementation("org.bouncycastle:bcprov-jdk18on:1.80")
    implementation("org.bouncycastle:bcpkix-jdk18on:1.80")
    implementation("org.bouncycastle:bctls-jdk18on:1.80")
    implementation("com.github.rhythmcache:spake2-kt:v1.0.2")
    implementation("androidx.core:core-ktx:1.15.0")
    testImplementation("junit:junit:4.13.2")
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

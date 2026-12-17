plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "dev.maxgram.app"
    compileSdk = 36
    ndkVersion = "30.0.16248370"
    sourceSets["main"].apply {
        kotlin.directories.add(layout.buildDirectory.dir("generated/uniffi").get().asFile.absolutePath)
        jniLibs.directories.add(layout.buildDirectory.dir("generated/jniLibs").get().asFile.absolutePath)
    }

    defaultConfig {
        applicationId = "dev.maxgram.app"
        minSdk = 29
        targetSdk = 36
        versionCode = 2
        versionName = "0.1.7-preview.1"

        ndk {
            abiFilters += "arm64-v8a"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            applicationIdSuffix = ".debug"
            isDebuggable = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        jniLibs {
            useLegacyPackaging = false
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.exifinterface)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)

    implementation("${libs.jna.get().group}:${libs.jna.get().name}:${libs.jna.get().version}@aar")

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}

val bridge = rootProject.file("rust/max-android-ffi")
val nativeDir = layout.buildDirectory.dir("generated/jniLibs")
val kotlinDir = layout.buildDirectory.dir("generated/uniffi")
val ndkHome = androidComponents.sdkComponents.ndkDirectory

val rustSysroot = providers.gradleProperty("rustSysroot")

val buildRustAndroid = tasks.register<Exec>("buildRustAndroid") {
    workingDir(bridge)
    inputs.files(fileTree(bridge) { exclude("target/**") })
    inputs.property("ndkVersion", android.ndkVersion!!)
    inputs.property("rustSysroot", rustSysroot.orElse(""))
    inputs.property("rustCompiler", providers.exec {
        commandLine("rustc", "-vV")
    }.standardOutput.asText)
    outputs.dir(nativeDir)
    doFirst { environment("ANDROID_NDK_HOME", ndkHome.get().asFile.absolutePath) }
    commandLine("cargo", "ndk", "-t", "arm64-v8a", "-P", "29", "-o",
        nativeDir.get().asFile, "rustc", "--release", "--locked", "--lib")
    rustSysroot.orNull?.let {
        args("--", "--sysroot", it)
    }
}

val generateKotlinBindings = tasks.register<Exec>("generateKotlinBindings") {
    dependsOn(buildRustAndroid)
    workingDir(bridge)
    inputs.dir(nativeDir)
    inputs.files(fileTree(bridge) { exclude("target/**") })
    outputs.dir(kotlinDir)
    commandLine("cargo", "run", "--locked", "--features", "bindgen", "--bin",
        "uniffi-bindgen", "--", "generate", "--library",
        nativeDir.get().file("arm64-v8a/libmax_android_ffi.so").asFile,
        "--language", "kotlin", "--no-format", "--out-dir", kotlinDir.get().asFile)
}

tasks.named("preBuild") { dependsOn(generateKotlinBindings) }

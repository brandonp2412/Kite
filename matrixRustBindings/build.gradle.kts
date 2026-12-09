import org.gradle.api.tasks.Exec

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidKotlinMultiplatformLibrary)
}

// Rust source paths must not depend on the builder's home directory. Both our
// signed GitHub release and F-Droid's independent build use this same prefix.
val cargoHomeForRust = providers.environmentVariable("CARGO_HOME").orNull
    ?: "${System.getProperty("user.home")}/.cargo"
val inheritedRustFlags = providers.environmentVariable("RUSTFLAGS").orNull?.trim().orEmpty()
val reproducibleRustFlags = listOf(
    inheritedRustFlags,
    "--remap-path-prefix=$cargoHomeForRust=/cargo",
).filter { it.isNotEmpty() }.joinToString(" ")
// matrix-sdk-ffi's vergen-gitcl build script uses `git rev-parse --short HEAD`.
// A shallow GitHub submodule clone resolves to 7 characters, whereas F-Droid's
// full clone needs 9 to be unique. Force the full hash without editing the
// upstream Rust submodule or any persistent Git configuration.
val inheritedGitConfigCount = providers.environmentVariable("GIT_CONFIG_COUNT")
    .orNull?.toIntOrNull() ?: 0

tasks.withType<Exec>().configureEach {
    environment("RUSTFLAGS", reproducibleRustFlags)
    environment("GIT_CONFIG_COUNT", (inheritedGitConfigCount + 1).toString())
    environment("GIT_CONFIG_KEY_$inheritedGitConfigCount", "core.abbrev")
    environment("GIT_CONFIG_VALUE_$inheritedGitConfigCount", "40")
}

val rustSdkDir = layout.projectDirectory.dir("../matrix-rust-sdk")
val generatedBindingsDir = layout.buildDirectory.dir("generated/uniffi/kotlin")

val isDesktopReleaseBuild = run {
    val explicitProfile = providers.gradleProperty("rustProfile").orNull?.lowercase()
    val explicitReleaseFlag = providers.gradleProperty("releaseBuild").orNull?.toBoolean()
    when {
        explicitProfile == "release" -> true
        explicitProfile == "reldev" -> false
        explicitProfile == "debug" -> false
        explicitReleaseFlag == true -> true
        else -> gradle.startParameter.taskNames.any {
            val name = it.lowercase()
            name.contains("release") || name.contains("package") || name.contains("distribut")
        }
    }
}

val desktopRustProfile = if (isDesktopReleaseBuild) "release" else "reldev"
val desktopLibraryName = when {
    org.gradle.internal.os.OperatingSystem.current().isWindows -> "matrix_sdk_ffi.dll"
    org.gradle.internal.os.OperatingSystem.current().isMacOsX -> "libmatrix_sdk_ffi.dylib"
    else -> "libmatrix_sdk_ffi.so"
}
val desktopLibrary = rustSdkDir.file("target/$desktopRustProfile/$desktopLibraryName")

val buildDesktopSdk = tasks.register<Exec>("buildDesktopSdk") {
    description = "Build matrix-sdk-ffi for the desktop host"
    group = "build"
    workingDir = rustSdkDir.asFile
    commandLine(
        listOf("cargo", "build") +
            (if (isDesktopReleaseBuild) listOf("--release") else listOf("--profile", "reldev")) +
            listOf("--package", "matrix-sdk-ffi"),
    )
    inputs.dir(rustSdkDir.dir("crates"))
    inputs.dir(rustSdkDir.dir("bindings"))
    inputs.file(rustSdkDir.file("Cargo.toml"))
    inputs.file(rustSdkDir.file("Cargo.lock"))
    outputs.file(desktopLibrary)
}

val generateFfiBindings = tasks.register<Exec>("generateFfiBindings") {
    description = "Generate Kotlin bindings for matrix-sdk-ffi"
    group = "build"
    dependsOn(buildDesktopSdk)
    workingDir = rustSdkDir.asFile
    commandLine(
        "cargo", "run",
        "--package", "uniffi-bindgen",
        "--", "generate",
        "--no-format",
        "--library",
        "--language", "kotlin",
        "--out-dir", generatedBindingsDir.get().asFile.absolutePath,
        desktopLibrary.asFile.absolutePath,
    )
    inputs.file(desktopLibrary)
    inputs.file(rustSdkDir.file("bindings/matrix-sdk-ffi/uniffi.toml"))
    outputs.dir(generatedBindingsDir)
}

val abiTargets = linkedMapOf(
    "arm64-v8a" to "aarch64-linux-android",
    "armeabi-v7a" to "armv7-linux-androideabi",
    "x86" to "i686-linux-android",
    "x86_64" to "x86_64-linux-android",
)

fun selectedAbis(buildType: String): List<String> {
    val configuredAbis = providers.gradleProperty("androidAbi")
        .orElse(providers.gradleProperty("android.injected.build.abi"))
        .orNull
        ?.split(',')
        ?.map(String::trim)
        ?.filter(String::isNotEmpty)
        ?.map { abi ->
            // Normalize armeabi
            if (abi == "armeabi") "armeabi-v7a" else abi
        }
        ?.distinct()
    val selected = configuredAbis?.takeIf(List<String>::isNotEmpty)
        ?: if (buildType == "release") abiTargets.keys.toList() else listOf("arm64-v8a")
    val unknown = selected - abiTargets.keys
    require(unknown.isEmpty()) {
        "Unsupported Android ABI(s): ${unknown.joinToString()}. Supported ABIs: ${abiTargets.keys.joinToString()}"
    }
    return selected.distinct()
}

fun registerAndroidRustBuild(buildType: String): TaskProvider<Task> {
    val rustProfileArgs = if (buildType == "release") {
        listOf("--release")
    } else {
        listOf("--profile", "reldev")
    }
    val abis = selectedAbis(buildType)
    val outputDir = layout.buildDirectory.dir("generated/android/$buildType/jniLibs")
    val abiTasks = abis.map { abi ->
        tasks.register<Exec>(
            "buildAndroid${buildType.replaceFirstChar(Char::uppercase)}${abi.replace("-", "").replaceFirstChar(Char::uppercase)}Sdk",
        ) {
            description = "Build matrix-sdk-ffi for Android $abi ($buildType)"
            group = "build"
            workingDir = rustSdkDir.asFile
            commandLine(
                listOf(
                    "cargo", "ndk",
                    "--target", abiTargets.getValue(abi),
                    "--output-dir", outputDir.get().asFile.absolutePath,
                    "build",
                ) + rustProfileArgs + listOf("--package", "matrix-sdk-ffi"),
            )
            inputs.dir(rustSdkDir.dir("crates"))
            inputs.dir(rustSdkDir.dir("bindings"))
            inputs.file(rustSdkDir.file("Cargo.toml"))
            inputs.file(rustSdkDir.file("Cargo.lock"))
            outputs.file(outputDir.map { it.file("$abi/libmatrix_sdk_ffi.so") })
        }
    }

    return tasks.register("buildAndroid${buildType.replaceFirstChar(Char::uppercase)}Sdk") {
        description = "Build matrix-sdk-ffi for the selected Android $buildType ABIs"
        group = "build"
        dependsOn(abiTasks)
    }
}

registerAndroidRustBuild("debug")
registerAndroidRustBuild("release")

kotlin {
    // This module only holds UniFFI-generated code, which we do not edit.
    compilerOptions {
        freeCompilerArgs.add("-Xwarning-level=UNUSED_EXPRESSION:disabled")
    }
    jvm {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
        }
    }
    android {
        namespace = "org.matrix.rustcomponents.sdk"
        compileSdk = 37
        minSdk = 26
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11)
        }
    }

    sourceSets {
        @OptIn(org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi::class)
        jvmMain {
            generatedKotlin.srcDir(generateFfiBindings)
            dependencies {
                api(libs.jna)
                implementation(libs.kotlinx.coroutines.core)
            }
        }
        @OptIn(org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi::class)
        androidMain {
            generatedKotlin.srcDir(generateFfiBindings)
            dependencies {
                api("net.java.dev.jna:jna:${libs.versions.jna.get()}@aar")
                implementation(libs.kotlinx.coroutines.core)
            }
        }
    }
}

import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.androidx.room)
    alias(libs.plugins.ksp)
    alias(libs.plugins.kotlinSerialization)
}

room {
    schemaDirectory("$projectDir/schemas")
}

kotlin {
    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        val platformSubdir = when {
            iosTarget.name.contains("Simulator", ignoreCase = true) -> "ios-arm64-simulator"
            else -> "ios-arm64"
        }

        val xcframeworksPath = File(project.rootProject.projectDir, "iosApp/build/ios_xcframework")

        // Configure the compilation to include C interop
        iosTarget.compilations.getByName("main") {
            val LiteRtLm by cinterops.creating {
                definitionFile.set(project.file("src/nativeInterop/cinterop/LiteRtLm.def"))

                val liteRtLmPath = File(xcframeworksPath, "LiteRtLm.xcframework/$platformSubdir")
                val gemmaPath = File(xcframeworksPath, "GemmaModelConstraintProvider.xcframework/$platformSubdir")

                compilerOpts(
                    "-F${liteRtLmPath.absolutePath}",
                    "-F${gemmaPath.absolutePath}"
                )
            }
        }

        iosTarget.binaries.framework {
            baseName = "Shared"
            isStatic = true

            val liteRtLmPath = File(xcframeworksPath, "LiteRtLm.xcframework/$platformSubdir")
            val gemmaPath = File(xcframeworksPath, "GemmaModelConstraintProvider.xcframework/$platformSubdir")

            linkerOpts(
                "-F${liteRtLmPath.absolutePath}",
                "-F${gemmaPath.absolutePath}",
                "-framework", "LiteRtLm",
                "-framework", "GemmaModelConstraintProvider"
            )
            linkerOpts.add("-lsqlite3")
        }
    }
    
    androidLibrary {
       namespace = "com.aayush.simpleai.shared"
       compileSdk = libs.versions.android.compileSdk.get().toInt()
       minSdk = libs.versions.android.minSdk.get().toInt()
    
       compilerOptions {
           jvmTarget = JvmTarget.JVM_11
       }
       androidResources {
           enable = true
       }
       withHostTest {
           isIncludeAndroidResources = true
       }
    }
    
    sourceSets {
        androidMain.dependencies {
            implementation(libs.compose.preview)
            implementation(libs.androidx.activity.compose)
            implementation(libs.ktor.client.okhttp)
            implementation(libs.koin.android)
            implementation(libs.gson)
            implementation(files("./libs/litertlm-android-modified.aar"))
            implementation(kotlin("reflect"))  // Required by AAR's ToolManager for runtime reflection
            implementation(libs.androidx.room.sqlite.wrapper)
        }
        commonMain.dependencies {
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.materialIconsExtended)
            implementation(libs.compose.ui)
            implementation(libs.compose.components.resources)
            implementation(libs.compose.preview)
            implementation(libs.androidx.lifecycle.viewmodelCompose)
            implementation(libs.androidx.lifecycle.runtimeCompose)

            implementation(libs.ksoup)
            implementation(libs.ktor.client.core)
            implementation(libs.okio)
            implementation(libs.kermit)

            implementation(libs.koin.core)
            implementation(libs.koin.compose)
            implementation(libs.koin.compose.viewmodel)
            implementation(libs.markdown)
            implementation(libs.markdown.code)
            implementation(libs.androidx.room.runtime)
            implementation(libs.androidx.sqlite.bundled)
            implementation(libs.kotlinx.serialization.json)
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
    }
}

dependencies {
    androidRuntimeClasspath(libs.compose.uiTooling)

    // Room's KSP processor must be wired per target so it can generate the
    // `actual` AppDatabaseConstructor for each platform.
    add("kspAndroid", libs.androidx.room.compiler)
    add("kspIosArm64", libs.androidx.room.compiler)
    add("kspIosSimulatorArm64", libs.androidx.room.compiler)
}
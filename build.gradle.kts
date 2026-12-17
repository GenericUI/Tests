import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    id("com.nexustools.knode.jest")
}

kjest {
    allowSkipModifierSelfTests.set(true)
}

kotlin {
    jvm {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_11)
        }
    }

    android {
        namespace = "com.nexustools.genericui.tests"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()

        withHostTestBuilder {
            sourceSetTreeName = "jest"
        }.configure {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
        }

        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_11)
        }
    }

    js {
        browser()
        nodejs()
    }

    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        browser()
    }

    mingwX64 {
        binaries.all {
            linkerOpts(
                "-lole32",
                "-lcomdlg32",
                "-lgdi32",
                "-luser32",
                "-lws2_32",
                "-lsecur32",
                "-lcrypt32",
                "-lwinhttp",
                "-lshell32",
                "-luuid",
                "-lwindowscodecs",
                "-liphlpapi",
                "-lmsimg32"
            )
        }
    }

    linuxX64()
    linuxArm64()
    macosArm64()
    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        val commonMain by getting {
            dependencies {
                api(project(":common"))
                api("com.nexustools.knode.jest:core:0.1.0-SNAPSHOT")
                implementation(libs.kotlinx.coroutines.core)
            }
        }

        val systemMain = maybeCreate("systemMain").apply {
            dependsOn(commonMain)
            dependencies {
                api(project(":system"))
            }
        }

        val desktopMain = maybeCreate("desktopMain").apply {
            dependsOn(systemMain)
            dependencies {
                api(project(":desktop"))
            }
        }

        val jvmMain by getting {
            dependsOn(desktopMain)
            kotlin.srcDir("src/jvmAndAndroidMain/kotlin")
            dependencies {
                api(project(":jvm"))
                implementation(libs.kotlinx.coroutinesSwing)
            }
        }

        val nativeDesktopMain = maybeCreate("nativeDesktopMain").apply {
            dependsOn(desktopMain)
        }

        val mingwMain = maybeCreate("mingwMain").apply {
            dependsOn(nativeDesktopMain)
        }

        val mingwX64Main by getting {
            dependsOn(mingwMain)
        }

        val macosMain = maybeCreate("macosMain").apply {
            dependsOn(nativeDesktopMain)
            dependencies {
                api(project(":apple"))
            }
        }

        val macosArm64Main by getting {
            dependsOn(macosMain)
        }

        val linuxMain = maybeCreate("linuxMain").apply {
            dependsOn(nativeDesktopMain)
        }

        val linuxX64Main by getting {
            dependsOn(linuxMain)
        }

        val linuxArm64Main by getting {
            dependsOn(linuxMain)
        }

        val mobileMain = maybeCreate("mobileMain").apply {
            dependsOn(systemMain)
            dependencies {
                api(project(":mobile"))
            }
        }

        val androidMain by getting {
            dependsOn(mobileMain)
            kotlin.srcDir("src/jvmAndAndroidMain/kotlin")
            dependencies {
                api(project(":jvm"))
                api(project(":tests:android-host-harness"))
                api(libs.robolectric.get().toString()) {
                    exclude(group = "junit", module = "junit")
                    exclude(group = "org.junit")
                }
            }
        }

        val iosMain = maybeCreate("iosMain").apply {
            dependsOn(mobileMain)
            dependencies {
                api(project(":apple"))
            }
        }

        val iosArm64Main by getting {
            dependsOn(iosMain)
        }

        val iosSimulatorArm64Main by getting {
            dependsOn(iosMain)
        }

        val webMain = maybeCreate("webMain").apply {
            dependsOn(commonMain)
            dependencies {
                api(project(":web"))
            }
        }

        val jsMain by getting {
            dependsOn(webMain)
        }

        val wasmJsMain by getting {
            dependsOn(webMain)
        }

        val commonJest = maybeCreate("commonJest").apply {
            dependencies {
            }
        }

        val jvmJest = maybeCreate("jvmJest").apply {
            dependsOn(commonJest)
            dependencies {
            }
        }

        val androidJest = maybeCreate("androidJest").apply {
            dependsOn(commonJest)
            dependencies {
            }
        }

        val nativeDesktopJest = maybeCreate("nativeDesktopJest").apply {
            dependsOn(commonJest)
        }

        val mingwJest = maybeCreate("mingwJest").apply {
            dependsOn(nativeDesktopJest)
        }

        val mingwX64Jest = maybeCreate("mingwX64Jest").apply {
            dependsOn(mingwJest)
        }

        val macosJest = maybeCreate("macosJest").apply {
            dependsOn(nativeDesktopJest)
        }

        val macosArm64Jest = maybeCreate("macosArm64Jest").apply {
            dependsOn(macosJest)
        }

        val linuxJest = maybeCreate("linuxJest").apply {
            dependsOn(nativeDesktopJest)
        }

        val linuxX64Jest = maybeCreate("linuxX64Jest").apply {
            dependsOn(linuxJest)
        }

        val linuxArm64Jest = maybeCreate("linuxArm64Jest").apply {
            dependsOn(linuxJest)
        }

        val iosJest = maybeCreate("iosJest").apply {
            dependsOn(commonJest)
        }

        val iosArm64Jest = maybeCreate("iosArm64Jest").apply {
            dependsOn(iosJest)
        }

        val iosSimulatorArm64Jest = maybeCreate("iosSimulatorArm64Jest").apply {
            dependsOn(iosJest)
        }

        val webJest = maybeCreate("webJest").apply {
            dependsOn(commonJest)
        }

        val jsJest = maybeCreate("jsJest").apply {
            dependsOn(webJest)
        }

        val wasmJsJest = maybeCreate("wasmJsJest").apply {
            dependsOn(webJest)
        }
    }
}

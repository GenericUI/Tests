import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    id("com.nexustools.knode.jest")
}

kotlin {
    android {
        namespace = "com.nexustools.genericui.tests.androidharness"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()

        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_11)
        }
    }

    sourceSets {
        val androidMain by getting {
            dependencies {
                api("com.nexustools.knode.jest:core:0.1.0-SNAPSHOT")
                implementation(libs.robolectric.get().toString()) {
                    exclude(group = "junit", module = "junit")
                    exclude(group = "org.junit")
                }
                implementation(libs.androidx.core.ktx)
                implementation(libs.androidx.appcompat)
            }
        }
    }
}

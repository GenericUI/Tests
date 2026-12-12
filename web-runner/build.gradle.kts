import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinJvm)
    `java-library`
    id("com.nexustools.knode.jest")
}

java {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_11)
    }
    target.compilations.maybeCreate("jest")
}

dependencies {
    implementation(project(":tests"))
    implementation(project(":desktop"))
    implementation(project(":extensions:ui:webview"))
    implementation(project(":extensions:ui:alien"))
    implementation(project(":extensions:graphics:canvas2d"))
    implementation("com.nexustools.knode.jest:core:0.1.0-SNAPSHOT")
    "jestImplementation"("com.nexustools.knode.jest:core:0.1.0-SNAPSHOT")
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutinesSwing)
}

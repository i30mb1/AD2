import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("multiplatform")
    id("com.android.kotlin.multiplatform.library")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
}

skipSharedMetadata()

/** Screens that are one for Android and the iPhone. */
kotlin {
    jvmToolchain(17)
    android {
        namespace = "$applicationID.${project.path.drop(1).replace(Regex("[-:]"), ".")}"
        compileSdk = 37
        minSdk = 33
        // the common texts, pictures and fonts go into the assets
        androidResources { enable = true }
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
        withHostTest { isIncludeAndroidResources = true }
    }
    iosArm64()
    iosSimulatorArm64()

    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }
}

tasks.withType<Test>().configureEach {
    // the same as in convention.android-base
    javaLauncher.set(project.extensions.getByType<JavaToolchainService>().launcherFor { languageVersion.set(JavaLanguageVersion.of(21)) })
}

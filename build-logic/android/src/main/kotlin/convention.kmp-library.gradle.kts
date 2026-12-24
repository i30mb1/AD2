import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("multiplatform")
    id("extensions")
}

skipSharedMetadata()

/**
 * The code is one for Android and the iPhone. Android takes the jvm part; on Windows the iPhone part is only compiled, a Mac links and runs it.
 *
 * Stands next to convention.kmp-compose: the plugin of Kotlin must be loaded once for all the common modules.
 */
kotlin {
    jvmToolchain(17)
    jvm {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }
    iosArm64()
    iosSimulatorArm64()

    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }
}

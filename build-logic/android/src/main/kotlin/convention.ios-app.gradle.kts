plugins {
    kotlin("multiplatform")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
}

skipSharedMetadata()

/** What Xcode takes: all the common code in one framework. */
kotlin {
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "Shared"
            // a dynamic one would have to be signed and put into the app separately
            isStatic = true
        }
    }
}

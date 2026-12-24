plugins {
    kotlin("plugin.serialization")
}

// in a common module it stands after convention.kmp-library
val isCommon = pluginManager.hasPlugin("org.jetbrains.kotlin.multiplatform")

dependencies {
    add(if (isCommon) "commonMainImplementation" else "implementation", versionCatalogs.named("libs").findLibrary("kotlinSerialization").get())
}

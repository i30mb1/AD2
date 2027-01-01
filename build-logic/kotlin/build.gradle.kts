plugins {
    `kotlin-dsl`
}

dependencies {
    implementation(libs.androidGradlePlugin)
    implementation(libs.kotlinGradlePlugin)
    implementation(libs.kspGradlePlugin)
    implementation(libs.kotlin.power.assert)
    implementation(libs.kotlin.serialization.plugin)
    implementation(projects.buildExtensions)
}

gradlePlugin {
    plugins {
        register("KotlinKspPlugin") {
            id = "n7.plugins.kotlin-ksp"
            implementationClass = "n7.plugins.KotlinKspPlugin"
            displayName = "Kotlin KSP Plugin"
        }
    }
}

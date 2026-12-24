plugins {
    id("convention.android-library")
    id("convention.compose")
}

android {
    buildFeatures {
        dataBinding = false
    }
}

dependencies {
    implementation(libs.metrics)
    api(projects.core.kit)
    implementation(projects.core.coroutines)

    api(libs.appCompat)
    api(libs.splashScreen)
    api(libs.material)
    implementation(libs.fragment.compose)

    implementation(projects.core.ktx)

    testImplementation(libs.test.junit.kotlin)
    testImplementation(libs.test.robolectric)
    testImplementation(libs.composeUITest)
    testImplementation(libs.composeUITestManifest)
    testImplementation(libs.test.runner)
}

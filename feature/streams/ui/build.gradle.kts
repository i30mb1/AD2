plugins {
    id("convention.android-library")
    id("convention.compose")
}

dependencies {
    implementation(libs.exoPlayer)
    implementation(libs.exoPlayerUI)
    implementation(libs.exoPlayerHLS)

    implementation(projects.core.commonAndroid)
    implementation(projects.core.dagger)
    implementation(projects.core.coroutines)
    implementation(projects.core.navigator)
    implementation(projects.core.retrofit)

    implementation(projects.feature.streams.screen)

    testImplementation(libs.test.junit.kotlin)
    testImplementation(libs.test.robolectric)
    testImplementation(libs.composeUITest)
}

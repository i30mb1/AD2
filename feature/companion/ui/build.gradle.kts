plugins {
    id("convention.android-library")
    id("convention.compose")
}

dependencies {
    implementation(projects.core.commonAndroid)
    implementation(projects.core.navigator)

    implementation(projects.feature.companion.screen)
}

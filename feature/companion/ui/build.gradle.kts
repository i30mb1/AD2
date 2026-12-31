plugins {
    id("convention.android-library")
    id("convention.compose")
}

dependencies {
    implementation(projects.core.commonAndroid)
    implementation(projects.core.dagger)
    implementation(projects.core.navigator)

    implementation(projects.feature.companion.screen)

    testImplementation(projects.feature.companion.engine)
    // the files the app has
    testImplementation(projects.feature.heroes.domain.impl)
    testImplementation(libs.test.junit.kotlin)
    testImplementation(libs.test.robolectric)
    testImplementation(libs.composeUITest)
    testImplementation(libs.composeUITestManifest)
}

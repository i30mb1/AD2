plugins {
    id("convention.android-library")
    id("convention.compose")
}

dependencies {
    implementation(projects.core.commonAndroid)
    implementation(projects.core.dagger)
    implementation(projects.core.coroutines)
    implementation(projects.core.logger.appLogger)
    implementation(projects.core.navigator)
    implementation(projects.core.ui)

    implementation(projects.feature.heroes.domain.api)
    implementation(projects.feature.heroes.screen)

    testImplementation(libs.test.junit.kotlin)
    testImplementation(libs.test.robolectric)
    testImplementation(libs.composeUITest)
    testImplementation(libs.composeUITestManifest)

    androidTestImplementation(libs.test.fragment)
    androidTestImplementation(libs.test.junit.kotlin)
    androidTestImplementation(libs.test.coroutines)
    androidTestImplementation(libs.test.mockk)
    androidTestImplementation(libs.test.espresso)
}

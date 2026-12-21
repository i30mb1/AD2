plugins {
    id("convention.android-library")
    id("convention.compose")
    id("convention.kotlin-serialization")
    id("n7.plugins.kotlin-ksp")
}

dependencies {
    implementation(projects.core.commonAndroid)
    implementation(projects.core.gameData)
    implementation(projects.core.dagger)
    implementation(projects.core.coroutines)
    implementation(projects.core.logger.appLogger)
    implementation(projects.core.navigator)

    implementation(projects.feature.companion.engine)
    implementation(projects.feature.companion.server)

    ksp(libs.daggerAnnotation)

    testImplementation(libs.test.junit)
    testImplementation(libs.test.junit.kotlin)
    testImplementation(libs.test.truth.jvm)
    testImplementation(libs.test.coroutines)
    testImplementation(libs.test.robolectric)
    testImplementation(libs.composeUITest)
    testImplementation(libs.composeUITestManifest)
}

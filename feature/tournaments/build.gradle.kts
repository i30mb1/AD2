plugins {
    id("convention.android-library")
    id("convention.compose")
    id("n7.plugins.kotlin-ksp")
}

android {
    // the library convention turns the debug variant off for modules that are not ui/impl/demo, unit tests run on release
    testBuildType = "release"
}

dependencies {
    api(libs.room.ktx)
    implementation(libs.workManager)
    implementation(libs.jsoup)

    implementation(projects.core.commonAndroid)
    implementation(projects.core.dagger)
    implementation(projects.core.coroutines)
    implementation(projects.core.logger.appLogger)
    implementation(projects.core.navigator)

    ksp(libs.daggerAnnotation)
    ksp(libs.room.compiler)

    testImplementation(libs.test.junit.kotlin)
    testImplementation(libs.test.robolectric)
}

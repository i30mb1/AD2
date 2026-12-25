plugins {
    id("convention.android-library")
    id("convention.kotlin-serialization")
    id("convention.compose")
    id("n7.plugins.kotlin-ksp")
}

android {
    testFixtures.enable = true
    buildFeatures {
        dataBinding = false
    }
}

dependencies {
    implementation(projects.feature.drawer.screen)
    implementation(projects.core.commonAndroid)
    implementation(projects.core.dagger)
    implementation(projects.core.coroutines)
    implementation(projects.core.logger.appLogger)
    implementation(projects.core.ui)
    implementation(projects.core.navigator)
    implementation(projects.core.appPreference)
    implementation(projects.core.retrofit)
    implementation(projects.feature.heroes.domain.api)
    implementation(projects.feature.items.domain.api)
    implementation(projects.feature.news.domain.api)

    ksp(libs.daggerAnnotation)

    testImplementation(testFixtures(projects.core.appPreference))
    testImplementation(testFixtures(projects.core.commonJvm))
    testImplementation(testFixtures(projects.core.logger.appLogger))
    testImplementation(libs.test.junit)
    testImplementation(libs.test.truth)
    testImplementation(libs.test.robolectric)
    testImplementation(libs.composeUITest)
    testImplementation(libs.composeUITestManifest)
}

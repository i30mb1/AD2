plugins {
    id("convention.android-library")
    id("convention.compose")
}

dependencies {
    implementation(libs.composePaging)

    implementation(projects.core.commonAndroid)
    implementation(projects.core.logger.appLogger)
    implementation(projects.core.navigator)
    implementation(projects.core.database)
    implementation(projects.core.appPreference)

    implementation(projects.feature.news.domain.api)
    implementation(projects.feature.news.screen)

    testImplementation(libs.test.junit)
}

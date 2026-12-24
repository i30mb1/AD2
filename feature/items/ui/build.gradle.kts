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

    implementation(projects.feature.items.domain.api)
    implementation(projects.feature.items.screen)
}

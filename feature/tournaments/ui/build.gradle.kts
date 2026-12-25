plugins {
    id("convention.android-library")
    id("convention.compose")
}

dependencies {
    implementation(projects.core.commonAndroid)
    implementation(projects.core.dagger)
    implementation(projects.core.coroutines)
    implementation(projects.core.navigator)

    implementation(projects.feature.tournaments.domain.data)
    implementation(projects.feature.tournaments.screen)
}

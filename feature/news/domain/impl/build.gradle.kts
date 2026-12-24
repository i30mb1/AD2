plugins {
    id("convention.android-library")
}

dependencies {
    api(projects.feature.news.domain.api)
    implementation(projects.feature.news.domain.data)

    implementation(projects.core.logger.appLogger)
    implementation(projects.core.coroutines)
}

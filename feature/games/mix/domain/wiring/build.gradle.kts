plugins {
    id("convention.android-library")
    id("n7.plugins.kotlin-ksp")
}

dependencies {
    api(projects.feature.games.room.impl)
    api(projects.feature.games.leaderboard.impl)
    implementation(projects.feature.games.xo.domain.impl)

    implementation(projects.core.coroutines)
    implementation(projects.core.dagger)
    implementation(projects.core.logger.appLogger)

    ksp(libs.daggerAnnotation)
}

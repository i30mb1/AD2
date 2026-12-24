plugins {
    id("convention.kmp-library")
    id("convention.kotlin-serialization")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.feature.games.room.api)
            api(libs.coroutines)
        }
    }
}

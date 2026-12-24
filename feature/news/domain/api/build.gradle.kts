plugins {
    id("convention.kmp-library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(libs.coroutines)
        }
    }
}

plugins {
    id("convention.kmp-library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.feature.games.room.api)

            implementation(projects.core.sockets)
            implementation(libs.atomicfu)
            implementation(libs.okio)
        }
        jvmTest.dependencies {
            implementation(libs.test.junit)
            implementation(libs.test.truth.jvm)
            implementation(libs.test.coroutines)
            implementation(libs.test.coroutines.debug)
        }
    }
}

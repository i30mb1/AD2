plugins {
    id("convention.kmp-library")
}

/** The raw sockets under the server of My match and the rooms of the games: java.net on Android, POSIX on the iPhone. */
kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(libs.atomicfu)
            // its IOException is what everything here throws
            api(libs.okio)
        }
        jvmTest.dependencies {
            implementation(libs.test.junit)
            implementation(libs.test.truth.jvm)
        }
    }
}

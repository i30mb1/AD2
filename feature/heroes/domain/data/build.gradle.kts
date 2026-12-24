plugins {
    id("convention.kmp-library")
    id("convention.kotlin-serialization")
}

/** What the app knows about the heroes, read from its files and from OpenDota: one for Android and the iPhone. */
kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.feature.heroes.domain.api)
            implementation(libs.kotlinSerialization)
        }
        jvmTest.dependencies {
            implementation(libs.test.junit)
        }
    }
}

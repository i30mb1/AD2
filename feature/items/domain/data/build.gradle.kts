plugins {
    id("convention.kmp-library")
    id("convention.kotlin-serialization")
}

/** What the files of the app say about the items: one for Android and the iPhone. */
kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.feature.items.domain.api)
            api(libs.kotlinSerialization)
        }
        jvmTest.dependencies {
            implementation(libs.test.junit)
        }
    }
}

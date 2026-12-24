plugins {
    id("convention.kmp-library")
    id("convention.kotlin-serialization")
}

/** The news of Steam: one for Android and the iPhone. */
kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.feature.news.domain.api)
            implementation(libs.ksoup)
        }
        jvmTest.dependencies {
            implementation(libs.test.junit)
        }
    }
}

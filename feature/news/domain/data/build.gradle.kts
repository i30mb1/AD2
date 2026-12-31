plugins {
    id("convention.kmp-library")
    id("convention.kotlin-serialization")
}

/** The news of Steam and the patches of Valve: one for Android and the iPhone. */
kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.feature.news.domain.api)
            implementation(libs.ksoup)
            implementation(libs.okio)
        }
        jvmTest.dependencies {
            implementation(libs.test.junit)
        }
    }
}

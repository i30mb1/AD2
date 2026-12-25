plugins {
    id("convention.kmp-library")
    id("convention.kotlin-serialization")
}

/** The matches of dota2.ru: one for Android and the iPhone. */
kotlin {
    sourceSets {
        commonMain.dependencies {
            api(libs.coroutines)
            implementation(libs.datetime)
            implementation(libs.ksoup)
        }
        jvmTest.dependencies {
            implementation(libs.test.junit)
        }
    }
}

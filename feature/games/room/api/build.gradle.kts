plugins {
    id("convention.kmp-library")
    id("convention.kotlin-serialization")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(libs.coroutines)
        }
        jvmTest.dependencies {
            implementation(libs.test.junit)
            implementation(libs.test.truth.jvm)
        }
    }
}

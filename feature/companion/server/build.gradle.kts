plugins {
    id("convention.kmp-library")
    id("convention.kotlin-serialization")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(libs.coroutines)
            implementation(libs.atomicfu)
            implementation(libs.okio)
        }
        jvmTest.dependencies {
            implementation(libs.test.junit)
            implementation(libs.test.truth.jvm)
        }
    }
}

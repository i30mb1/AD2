plugins {
    id("convention.kmp-library")
    id("convention.kotlin-serialization")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.sockets)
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

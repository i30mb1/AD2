plugins {
    id("convention.kmp-library")
    id("convention.kotlin-serialization")
}

kotlin {
    sourceSets {
        jvmTest.dependencies {
            implementation(libs.test.junit)
            implementation(libs.test.truth.jvm)
        }
    }
}

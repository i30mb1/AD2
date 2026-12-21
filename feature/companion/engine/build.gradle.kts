plugins {
    id("convention.kotlin-jvm")
    id("convention.kotlin-serialization")
}

dependencies {
    testImplementation(libs.test.junit)
    testImplementation(libs.test.truth.jvm)
}

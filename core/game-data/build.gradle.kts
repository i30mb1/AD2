plugins {
    id("convention.android-library")
    id("convention.kotlin-serialization")
}

android {
    testBuildType = "release"
}

dependencies {
    implementation(libs.kotlinSerialization)
    implementation(libs.workManager)
    testImplementation(libs.test.junit)
}

val catalogFixture = providers.gradleProperty("catalogFixture")
tasks.withType<Test>().configureEach {
    if (catalogFixture.isPresent) {
        val fixture = rootProject.file(catalogFixture.get())
        inputs.dir(fixture)
        systemProperty("catalog.fixture", fixture.absolutePath)
    }
}

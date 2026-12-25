plugins {
    id("convention.android-library")
}

dependencies {
    api(libs.exoPlayer)

    implementation(projects.core.commonAndroid)
}

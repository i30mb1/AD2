plugins {
    `kotlin-dsl`
}

dependencies {
    implementation(libs.spotlessPlugin)
    implementation(libs.detektPlugin)
    implementation(libs.detektCli)

    implementation(projects.buildExtensions)
}

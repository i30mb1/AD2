plugins {
    id("convention.android-library")
    id("n7.plugins.kotlin-ksp")
}

dependencies {
    api(libs.room.ktx)

    implementation(libs.room.paging)

    implementation(projects.core.dagger)

    ksp(libs.room.compiler)
    ksp(libs.daggerAnnotation)
}

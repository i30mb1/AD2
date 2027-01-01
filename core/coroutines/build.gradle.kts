plugins {
    id("convention.kotlin-jvm")
    id("n7.plugins.kotlin-ksp")
}

dependencies {
    api(libs.coroutines)

    implementation(projects.core.dagger)

    // for CoroutineTestRule: who takes the rule has both libraries in the tests, the app must not get them
    compileOnly(libs.test.junit)
    compileOnly(libs.test.coroutines)

    ksp(libs.daggerAnnotation)

    testImplementation(libs.test.junit)
    testImplementation(libs.test.coroutines)
    testImplementation(libs.test.coroutines.debug)
    testImplementation(libs.test.truth.jvm)
}

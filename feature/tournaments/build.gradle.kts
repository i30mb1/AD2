plugins {
    id("convention.android-library")
    id("convention.compose")
    id("n7.plugins.kotlin-ksp")
}

// the module is built in release only (see convention.android-library), its unit tests run on that variant
androidComponents {
    beforeVariants(selector().withBuildType("release")) { variantBuilder ->
        (variantBuilder as com.android.build.api.variant.HasUnitTestBuilder).enableUnitTest = true
    }
}

dependencies {
    api(libs.room.ktx)
    implementation(libs.workManager)
    implementation(libs.jsoup)

    implementation(projects.core.commonAndroid)
    implementation(projects.core.dagger)
    implementation(projects.core.coroutines)
    implementation(projects.core.logger.appLogger)
    implementation(projects.core.navigator)

    ksp(libs.daggerAnnotation)
    ksp(libs.room.compiler)

    testImplementation(libs.test.junit.kotlin)
}

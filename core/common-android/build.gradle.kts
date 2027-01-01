plugins {
    id("convention.android-library") // возможно стоит заменить на kotlinLibrary() и использовать зависимости compileOnly("com.google.android:android:4.1.1.4")
    id("convention.compose")
}

android {
    // у library модулей (не ui/impl/demo) debug вариант выключен, unit тесты гоняем на release
    testBuildType = "release"
}

dependencies {
    api(libs.recyclerView)
    api(libs.paging3)
    api(libs.viewmodel)
    api(libs.lifecycleRuntime)
    api(libs.fragment)

    api(projects.core.ui)
    api(projects.core.ktx)
    api(projects.core.dagger)
    api(projects.core.commonJvm)

    testImplementation(libs.test.junit)
    testImplementation(libs.test.truth)
    testImplementation(libs.test.core)
    testImplementation(libs.test.robolectric)
}

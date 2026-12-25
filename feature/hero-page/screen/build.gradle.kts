plugins {
    id("convention.kmp-compose")
    id("convention.kotlin-serialization")
}

/** The page of a hero, one for Android and the iPhone. */
kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.kit)
            implementation(projects.feature.heroes.domain.api)

            api(libs.cmpFoundation)
            api(libs.cmpUi)
            api(libs.cmpViewModel)
            implementation(libs.cmpLifecycle)
            implementation(libs.cmpMaterialIcons)
            implementation(libs.cmpResources)
        }
        iosMain.dependencies {
            implementation(libs.okio)
        }
        getByName("androidHostTest").dependencies {
            implementation(libs.test.junit)
            implementation(libs.test.junit.kotlin)
            implementation(libs.test.coroutines)
            implementation(libs.test.robolectric)
            implementation(libs.composeActivity)
            implementation(libs.composeUITest)
            implementation(libs.composeUITestManifest)
        }
    }
}

compose.resources {
    packageOfResClass = "n7.ad2.hero.page.resources"
}

plugins {
    id("convention.kmp-compose")
}

/** The schedule of the matches and the page of a match, one for Android and the iPhone. */
kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.feature.tournaments.domain.data)
            implementation(projects.core.kit)

            api(libs.cmpFoundation)
            api(libs.cmpUi)
            api(libs.cmpViewModel)
            implementation(libs.cmpLifecycle)
            implementation(libs.cmpMaterialIcons)
            implementation(libs.cmpResources)
            implementation(libs.datetime)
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
    packageOfResClass = "n7.ad2.tournaments.resources"
}

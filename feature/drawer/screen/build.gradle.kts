plugins {
    id("convention.kmp-compose")
}

/** The menu under the screens: the cards of the sections with their live numbers and the tile of the device, one for Android and the iPhone. */
kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.kit)
            implementation(projects.feature.heroes.domain.api)
            implementation(projects.feature.items.domain.api)
            implementation(projects.feature.news.domain.api)

            api(libs.cmpFoundation)
            api(libs.cmpUi)
            implementation(libs.cmpMaterial)
            implementation(libs.cmpMaterialIcons)
            implementation(libs.cmpResources)
        }
        getByName("androidHostTest").dependencies {
            implementation(libs.test.junit)
            implementation(libs.test.junit.kotlin)
            implementation(libs.test.truth.jvm)
            implementation(libs.test.coroutines)
            implementation(libs.test.robolectric)
            implementation(libs.composeActivity)
            implementation(libs.composeUITest)
            implementation(libs.composeUITestManifest)
        }
    }
}

compose.resources {
    packageOfResClass = "n7.ad2.drawer.resources"
}

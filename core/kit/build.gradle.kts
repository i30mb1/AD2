plugins {
    id("convention.kmp-compose")
}

/** The theme and the views all the sections share, one for Android and the iPhone. */
kotlin {
    sourceSets {
        commonMain.dependencies {
            api(libs.cmpFoundation)
            api(libs.cmpUi)
            api(libs.cmpMaterial)
            implementation(libs.cmpMaterialIcons)
            implementation(libs.cmpResources)
        }
        androidMain.dependencies {
            implementation(libs.composeActivity)
            implementation(libs.composeCoil)
        }
        iosMain.dependencies {
            implementation(libs.cmpNavigationEvent)
            implementation(libs.okio)
        }
        iosTest.dependencies {
            implementation(kotlin("test"))
        }
        getByName("androidHostTest").dependencies {
            implementation(libs.test.junit)
            implementation(libs.test.junit.kotlin)
            implementation(libs.test.truth.jvm)
            implementation(libs.test.robolectric)
            implementation(libs.composeUITest)
            implementation(libs.composeUITestManifest)
        }
    }
}

compose.resources {
    packageOfResClass = "n7.ad2.core.kit.resources"
}

plugins {
    id("convention.kmp-compose")
    id("convention.kotlin-serialization")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.feature.companion.engine)
            implementation(projects.feature.companion.server)

            api(libs.cmpFoundation)
            api(libs.cmpUi)
            api(libs.cmpViewModel)
            implementation(libs.cmpLifecycle)
            implementation(libs.cmpResources)
            implementation(libs.atomicfu)
            implementation(libs.okio)
        }
        androidMain.dependencies {
            implementation(libs.composeActivity)
            implementation(libs.composeCoil)
        }
        iosMain.dependencies {
            implementation(libs.cmpNavigationEvent)
        }
        getByName("androidHostTest").dependencies {
            implementation(libs.test.junit)
            implementation(libs.test.junit.kotlin)
            implementation(libs.test.truth.jvm)
            implementation(libs.test.coroutines)
            implementation(libs.test.robolectric)
            implementation(libs.composeUITest)
            implementation(libs.composeUITestManifest)
        }
    }
}

compose.resources {
    packageOfResClass = "n7.ad2.companion.resources"
}

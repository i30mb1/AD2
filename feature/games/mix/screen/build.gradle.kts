plugins {
    id("convention.kmp-compose")
    id("convention.kotlin-serialization")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.kit)
            api(projects.feature.games.room.api)
            api(projects.feature.games.leaderboard.api)
            api(projects.feature.games.xo.domain.api)
            api(projects.feature.heroes.domain.api)

            api(libs.cmpFoundation)
            api(libs.cmpUi)
            api(libs.cmpViewModel)
            implementation(libs.cmpLifecycle)
            implementation(libs.cmpResources)
            implementation(libs.datetime)
        }
        androidMain.dependencies {
            implementation(libs.composeCoil)
        }
        iosMain.dependencies {
            implementation(projects.core.sockets)
            implementation(projects.feature.games.room.impl)
            implementation(libs.okio)
        }
        getByName("androidHostTest").dependencies {
            // the rooms over real sockets on the loopback for the party tests
            implementation(projects.feature.games.room.impl)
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
    packageOfResClass = "n7.ad2.games.resources"
}

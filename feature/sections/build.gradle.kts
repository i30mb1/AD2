plugins {
    id("convention.kmp-compose")
}

/** The app for the iPhone: the bar with the sections and what is opened over them. Android has its own menu. */
kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.kit)
            api(projects.feature.companion.screen)
            api(projects.feature.games.mix.screen)
            api(projects.feature.heroPage.screen)
            api(projects.feature.streams.screen)
            implementation(projects.feature.heroes.domain.api)
            implementation(projects.feature.heroes.domain.data)
            implementation(projects.feature.heroes.screen)
            implementation(projects.feature.itemPage.screen)
            implementation(projects.feature.items.domain.api)
            implementation(projects.feature.items.domain.data)
            implementation(projects.feature.items.screen)
            implementation(projects.feature.news.domain.api)
            implementation(projects.feature.news.domain.data)
            implementation(projects.feature.news.screen)
            implementation(projects.feature.tournaments.screen)

            api(libs.cmpFoundation)
            api(libs.cmpUi)
            implementation(libs.cmpLifecycle)
            implementation(libs.cmpMaterial)
            implementation(libs.cmpNavigationEvent)
            implementation(libs.cmpResources)
            implementation(libs.cmpViewModel)
        }
        getByName("androidHostTest").dependencies {
            implementation(libs.test.junit)
            implementation(libs.test.junit.kotlin)
            implementation(libs.test.robolectric)
            implementation(libs.composeActivity)
            implementation(libs.composeUITest)
            implementation(libs.composeUITestManifest)
        }
    }
}

compose.resources {
    packageOfResClass = "n7.ad2.sections.resources"
}

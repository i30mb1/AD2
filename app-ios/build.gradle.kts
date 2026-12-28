plugins {
    id("convention.ios-app")
    id("convention.kotlin-serialization")
}

/** The app for the iPhone: what the common sections ask of the phone. Its Xcode project is in iosApp. */
kotlin {
    sourceSets {
        iosMain.dependencies {
            implementation(projects.feature.sections)
            implementation(projects.core.kit)
            implementation(projects.feature.heroes.domain.api)
            implementation(projects.feature.heroPage.screen)
            implementation(projects.feature.streams.screen)
            implementation(libs.okio)
        }
        iosTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}

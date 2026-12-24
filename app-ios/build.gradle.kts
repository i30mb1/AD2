plugins {
    id("convention.ios-app")
    id("convention.kotlin-serialization")
}

/** The app for the iPhone, for now it is only "My match". Its Xcode project is in iosApp. */
kotlin {
    sourceSets {
        iosMain.dependencies {
            implementation(projects.feature.companion.screen)
            implementation(projects.core.kit)
        }
    }
}

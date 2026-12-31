plugins {
    id("com.android.test")
    id("convention.android-base")
    alias(libs.plugins.baselineProfile)
}

android {
    namespace = "n7.ad2.macrobenchmark"
    compileSdk = 37

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    defaultConfig {
        minSdk = 33
        targetSdk = 37
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    targetProjectPath = ":app"

    testOptions.managedDevices.localDevices {
        create("pixel6Api34") {
            device = "Pixel 6"
            apiLevel = 34
            systemImageSource = "google"
        }
    }
}

// Gradle downloads and starts this emulator itself: the profile does not depend on what is plugged in
baselineProfile {
    managedDevices += "pixel6Api34"
    useConnectedDevices = false
}

dependencies {
    implementation(libs.test.uiautomator)
    implementation(libs.test.junit.kotlin)
    implementation(libs.benchmarkMacro)
}

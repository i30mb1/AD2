import com.android.build.gradle.internal.cxx.configure.gradleLocalProperties
import com.github.triplet.gradle.androidpublisher.ReleaseStatus

plugins {
    id("convention.android-application")
    id("n7.plugins.kotlin-ksp")
    id("com.github.triplet.play") version "4.1.1"
    alias(libs.plugins.baselineProfile)
}

baselineProfile {
    // the code of the start goes into the first dex
    dexLayoutOptimization = true
}

play {
    serviceAccountCredentials.set(rootProject.file("play-service-account.json"))
    defaultToAppBundles.set(true)
    track.set("production")
    releaseStatus.set(ReleaseStatus.COMPLETED)
}

base {
    archivesName.set("$applicationID-${getVersionName()}")
}

android {
    lint {
        abortOnError = true
    }
    namespace = applicationID
    defaultConfig {
        applicationId = applicationID
        versionCode = getVersionCode()
        versionName = getVersionName()

        resourceConfigurations.addAll(listOf("ru", "en"))
    }

    signingConfigs {
        getByName("debug") { /* automatic signs with debug key*/ }
        create("release") {
            val properties = gradleLocalProperties(rootDir, providers)
            if (properties.containsKey("SIGNING_FILE")) {
                storeFile = file("key.jks")
                storePassword = properties.getProperty("STORE_PASSWORD")
                keyAlias = properties.getProperty("KEY_ALIAS")
                keyPassword = properties.getProperty("KEY_PASSWORD")
            }
        }
    }

    buildFeatures {
        buildConfig = true
        resValues = true
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
            isDebuggable = true
            applicationIdSuffix = ".debug"
            versionNameSuffix = "/debug"
            signingConfig = signingConfigs.getByName("debug")
            resValue("string", "app_name", "AD2-D")
        }
        release {
            optimization {
                enable = true
            }
            isDebuggable = false
            signingConfig = signingConfigs.getByName("release")
        }
        // the next two belong to the baseline profile plugin: it records the profile on the first one and measures the start on the second.
        // They are here to be installed next to the release from Play, without touching its data
        create("nonMinifiedRelease") {
            applicationIdSuffix = ".benchmark"
            signingConfig = signingConfigs.getByName("debug")
        }
        create("benchmarkRelease") {
            initWith(getByName("release"))
            applicationIdSuffix = ".benchmark"
            signingConfig = signingConfigs.getByName("debug")
        }
    }

//    flavorDimensions += "environment"
//    productFlavors {
//        create("dev") {
//            dimension = "environment"
//            applicationIdSuffix = ".dev"
//            versionNameSuffix = "/dev"
//        }
//        create("prod") {
//            dimension = "environment"
//            applicationIdSuffix = ".prod"
//            versionNameSuffix = "/prod"
//        }
//    }
//    variantFilter {
//        if (name == "devDebug" || name == "devRelease") ignore = true
//    }

//    setDynamicFeatures(mutableSetOf(":feature_streams"))

    testOptions {
        unitTests.apply {
            isIncludeAndroidResources = true
        }
    }
}

dependencies {
    implementation(fileTree(mapOf("dir" to "libs", "include" to listOf("*.jar"))))
    implementation(libs.ticker)
    implementation(libs.viewPager2)
    implementation(libs.instantApps)
    implementation(libs.workManager)
    implementation(libs.performance)
    implementation(libs.performancePlayServices)
    implementation(libs.androidStartup)

    ksp(libs.daggerAnnotation)

    implementation(projects.core.commonAndroid)
    implementation(projects.core.ui)
    implementation(projects.core.ktx)
    implementation(projects.core.dagger)
    implementation(projects.core.logger.appLogger)
    implementation(projects.core.coroutines)
    implementation(projects.core.database)
    implementation(projects.core.navigator)
    implementation(projects.core.appPreference)
    implementation(projects.core.retrofit)
    implementation(projects.core.updateManager)
    implementation(projects.core.commonApplication)

    implementation(projects.feature.streams.ui)
    implementation(projects.feature.heroes.ui)
    implementation(projects.feature.heroes.domain.impl)
    implementation(projects.feature.heroes.domain.wiring)

    implementation(projects.feature.items.ui)
    implementation(projects.feature.items.domain.impl)
    implementation(projects.feature.items.domain.wiring)

    implementation(projects.feature.games.mix.ui)
    implementation(projects.feature.games.mix.domain.impl)
    implementation(projects.feature.games.mix.domain.wiring)

    implementation(projects.feature.tournaments.ui)

    implementation(projects.feature.news.ui)
    implementation(projects.feature.news.domain.impl)
    implementation(projects.feature.news.domain.wiring)

    implementation(projects.feature.drawer.ui)

    implementation(projects.feature.heroPage.ui)

    implementation(projects.feature.itemPage.ui)
    implementation(projects.feature.companion.ui)

    baselineProfile(projects.macroBenchmark)

    testImplementation(libs.test.junit)
    testImplementation(libs.test.truth.jvm)

    androidTestImplementation(libs.test.espresso)
    androidTestImplementation(libs.test.runner)
    androidTestImplementation(libs.test.rules)
    androidTestImplementation(libs.test.junit.kotlin)
}

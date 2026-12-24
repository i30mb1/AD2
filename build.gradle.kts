plugins {
    // loads the Android and Kotlin plugins once for all the modules: the modules for the iPhone share a service of the Kotlin plugin,
    // and :app with its own set of plugins would get another copy of it
    id("convention.android-base") apply false
    id("bump-version-plugin")
    id("measure-build-plugin")
//    id("convention.detekt")
//    id("convention.spotless")
    id("com.osacky.doctor") version "0.9.1" apply false
//    id("com.autonomousapps.dependency-analysis") version "1.0.0-rc02"
    // https://arrow-kt.io/docs/meta/analysis/
}

// if (!isCI()) {
//    apply(plugin = "com.osacky.doctor")
// }

bumpVersionConfig {
    isEnabled = true
}

branchComparison {
    baseBranch.set("v1")
    iterations.set(3)
    warmupRuns.set(1)
    targetTasks.set(listOf(":app:help"))
    outputDir.set("gradle/profiler/last-output")
}

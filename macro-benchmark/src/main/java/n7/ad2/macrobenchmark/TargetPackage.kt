package n7.ad2.macrobenchmark

import androidx.test.platform.app.InstrumentationRegistry

/** The baseline profile plugin says which app it has installed. */
internal val targetPackage: String
    get() = checkNotNull(InstrumentationRegistry.getArguments().getString("androidx.benchmark.targetPackageName")) { "run it with Gradle" }

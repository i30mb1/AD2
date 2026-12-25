package n7.ad2.streams.api

import android.app.Application
import n7.ad2.coroutines.DispatchersProvider
import n7.ad2.dagger.Dependencies
import n7.ad2.streams.internal.OkHttpStreams
import okhttp3.OkHttpClient

interface StreamsDependencies : Dependencies {
    val application: Application
    val okHttpClient: OkHttpClient
    val dispatchersProvider: DispatchersProvider
}

internal fun StreamsDependencies.streams() = Streams(OkHttpStreams(application) { okHttpClient }, dispatchersProvider.IO)

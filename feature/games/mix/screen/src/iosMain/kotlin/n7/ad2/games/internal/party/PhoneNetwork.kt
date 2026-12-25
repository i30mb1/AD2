package n7.ad2.games.internal.party

import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import n7.ad2.feature.games.xo.domain.GetNetworkStateUseCase
import n7.ad2.feature.games.xo.domain.model.NetworkState
import n7.ad2.games.api.Background
import n7.ad2.sockets.LanAddress
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationDidEnterBackgroundNotification
import platform.UIKit.UIApplicationWillEnterForegroundNotification
import platform.UIKit.UIBackgroundTaskInvalid

private val LOOK_EVERY = 3.seconds

/** The address of the iPhone in the Wi-Fi or in its own hotspot: the system tells nothing about the second, so it is looked at. */
internal class PhoneNetworkState : GetNetworkStateUseCase {
    override fun invoke(): Flow<NetworkState> = flow {
        while (true) {
            emit(LanAddress.choose(LanAddress.read())?.let { NetworkState.Connected(it) } ?: NetworkState.Disconnected)
            delay(LOOK_EVERY)
        }
    }.distinctUntilChanged()
}

internal object PhoneBackground : Background {

    override val isHidden: Flow<Boolean> = callbackFlow {
        val center = NSNotificationCenter.defaultCenter
        val observers = listOf(UIApplicationDidEnterBackgroundNotification to true, UIApplicationWillEnterForegroundNotification to false)
            .map { (name, isHidden) -> center.addObserverForName(name, `object` = null, queue = NSOperationQueue.mainQueue) { trySend(isHidden) } }
        awaitClose { observers.forEach { center.removeObserver(it) } }
    }

    override fun keepScreenOn(isOn: Boolean) {
        UIApplication.sharedApplication.idleTimerDisabled = isOn
    }

    override fun stay(onTimeUp: () -> Unit): (() -> Unit)? {
        val app = UIApplication.sharedApplication
        var task = UIBackgroundTaskInvalid
        val stop = {
            if (task != UIBackgroundTaskInvalid) app.endBackgroundTask(task)
            task = UIBackgroundTaskInvalid
        }
        task = app.beginBackgroundTaskWithExpirationHandler {
            onTimeUp()
            stop()
        }
        return stop.takeIf { task != UIBackgroundTaskInvalid }
    }
}

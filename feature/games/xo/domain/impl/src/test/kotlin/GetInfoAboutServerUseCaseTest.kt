import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.async
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import n7.ad2.coroutines.DispatchersProvider
import n7.ad2.feature.games.xo.domain.internal.registrator.GetInfoAboutServerUseCase
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetAddress
import java.util.concurrent.Executor

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
internal class GetInfoAboutServerUseCaseTest {

    private val manager = mockk<NsdManager>(relaxed = true)
    private lateinit var callback: NsdManager.ServiceInfoCallback
    private lateinit var executor: Executor

    init {
        every { manager.registerServiceInfoCallback(any<NsdServiceInfo>(), any<Executor>(), any<NsdManager.ServiceInfoCallback>()) } answers {
            executor = secondArg()
            callback = thirdArg()
        }
    }

    @Test
    fun `Android may tell about the same phone twice before it stops`() = runTest {
        val server = resolving()
        // both words are on the way already when the first one is heard
        executor.execute { callback.onServiceUpdated(phone(ADDRESS)) }
        executor.execute { callback.onServiceUpdated(phone(ADDRESS)) }
        runCurrent()

        assertThat(server.await().run { "$name $ip:$port" }).isEqualTo("phone $ADDRESS:3000")
        verify(exactly = 1) { manager.unregisterServiceInfoCallback(callback) }
    }

    @Test
    fun `a phone without an address is waited for`() = runTest {
        val server = resolving()
        executor.execute { callback.onServiceUpdated(phone(address = null)) }
        runCurrent()
        assertThat(server.isCompleted).isFalse()

        executor.execute { callback.onServiceUpdated(phone(ADDRESS)) }
        assertThat(server.await().run { "$name $ip:$port" }).isEqualTo("phone $ADDRESS:3000")
    }

    @Test
    fun `nobody waits any more`() = runTest {
        val server = resolving()
        server.cancel()
        runCurrent()
        executor.execute { callback.onServiceUpdated(phone(ADDRESS)) }
        runCurrent()
        verify(exactly = 1) { manager.unregisterServiceInfoCallback(callback) }
    }

    private fun TestScope.resolving() = StandardTestDispatcher(testScheduler).let { dispatcher ->
        val dispatchers = object : DispatchersProvider() {
            override val Default = dispatcher
        }
        async { GetInfoAboutServerUseCase(dispatchers, logger = mockk(relaxed = true)).resolve(manager, phone(address = null)) }.also { runCurrent() }
    }

    private fun phone(address: String?) = NsdServiceInfo().apply {
        serviceName = "phone"
        port = 3000
        hostAddresses = listOfNotNull(address?.let(InetAddress::getByName))
    }

    private companion object {
        const val ADDRESS = "192.168.1.15"
    }
}

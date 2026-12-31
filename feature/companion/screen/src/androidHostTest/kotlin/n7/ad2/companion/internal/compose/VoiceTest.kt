package n7.ad2.companion.internal.compose

import android.media.AudioManager
import android.speech.tts.TextToSpeech
import android.view.accessibility.AccessibilityManager
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import com.google.common.truth.Truth.assertThat
import java.util.Locale
import n7.ad2.companion.engine.RuneSpot
import n7.ad2.companion.engine.Signal
import n7.ad2.companion.internal.CompanionState
import n7.ad2.companion.internal.Reminders
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowTextToSpeech

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-w390dp-h844dp-xhdpi")
class VoiceTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val rune = Signal.Rune(1, RuneSpot.TOP, 12, .425f, .63f)
    private var signal: Signal? by mutableStateOf(null)

    @After
    fun forget() = ShadowTextToSpeech.reset()

    private fun give(next: Signal?) {
        signal = next
        compose.waitForIdle()
    }

    // ---- when and what

    private class FakeVoice(override var isScreenReaderOn: Boolean = false) : Voice {
        val calls = mutableListOf<String>()
        override fun start() = record("start")
        override fun say(words: String) = record(words)
        override fun stop() = record("stop")

        private fun record(call: String) {
            calls += call
        }
    }

    private var voice: FakeVoice? by mutableStateOf(FakeVoice())
    private fun show() {
        compose.setContent { SignalAttention(signal, voice) }
        compose.waitForIdle()
    }

    @Test
    fun `every signal is said once in one line`() {
        show()
        give(rune)
        give(rune.copy(seconds = 11))
        give(null)
        give(rune)
        give(Signal.NoTeleport(2))
        assertThat(voice?.calls).containsExactly("start", "Проверь верхнюю руну", "Нет телепорта").inOrder()
    }

    @Test
    fun `a screen reader says it instead`() {
        voice = FakeVoice(isScreenReaderOn = true)
        show()
        give(rune)
        assertThat(voice?.calls).containsExactly("start")
    }

    @Test
    fun `behind another app the voice is let go and nothing is said, not even later`() {
        show()
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        give(rune)
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        assertThat(voice?.calls).containsExactly("start", "stop").inOrder()

        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()
        assertThat(voice?.calls).containsExactly("start", "stop", "start").inOrder()
    }

    @Test
    fun `the voice lives while the switch is on, turning it on does not say the old signal`() {
        val fake = voice
        voice = null
        show()
        give(rune)
        voice = fake
        compose.waitForIdle()
        assertThat(fake?.calls).containsExactly("start")
        voice = null
        compose.waitForIdle()
        assertThat(fake?.calls).containsExactly("start", "stop").inOrder()
    }

    // ---- the voice of Android

    private var reminders by mutableStateOf(Reminders(isVoiceOn = true))
    private val engine get() = shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance())
    private val audio get() = shadowOf(compose.activity.getSystemService(AudioManager::class.java))

    private fun showMatch(status: Int = TextToSpeech.SUCCESS) {
        ShadowTextToSpeech.addLanguageAvailability(Locale.forLanguageTag("ru-RU"))
        compose.setContent { CompanionScreen(CompanionState.Live(live { copy(signal = this@VoiceTest.signal) }.live, reminders), RecordedActions(), catalog) }
        compose.waitForIdle()
        if (reminders.isVoiceOn) engine.onInitListener.onInit(status)
    }

    @Test
    fun `the phone speaks the language of the app and other sounds are quieter meanwhile`() {
        showMatch()
        assertThat(engine.currentLanguage).isEqualTo(Locale.forLanguageTag("ru-RU"))
        give(rune)
        assertThat(engine.spokenTextList).containsExactly("Проверь верхнюю руну")
        assertThat(audio.lastAudioFocusRequest.audioFocusRequest.focusGain).isEqualTo(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)

        reminders = Reminders()
        compose.waitForIdle()
        assertThat(engine.isShutdown).isTrue()
    }

    @Test
    fun `other sounds are loud again after the words`() {
        showMatch()
        give(rune)
        assertThat(audio.lastAbandonedAudioFocusRequest).isEqualTo(audio.lastAudioFocusRequest.audioFocusRequest)
    }

    @Test
    fun `a call is not talked over`() {
        audio.setNextFocusRequestResponse(AudioManager.AUDIOFOCUS_REQUEST_FAILED)
        showMatch()
        give(rune)
        assertThat(engine.spokenTextList).isEmpty()
    }

    @Test
    fun `without the switch there is no engine`() {
        reminders = Reminders()
        showMatch()
        give(rune)
        assertThat(ShadowTextToSpeech.getLastTextToSpeechInstance()).isNull()
    }

    @Test
    fun `a phone without a voice is silent and touches no other sound`() {
        showMatch(status = TextToSpeech.ERROR)
        give(rune)
        assertThat(engine.spokenTextList).isEmpty()
        assertThat(audio.lastAudioFocusRequest).isNull()
    }

    @Test
    fun `with TalkBack the phone does not say it twice`() {
        shadowOf(compose.activity.getSystemService(AccessibilityManager::class.java)).run {
            setEnabled(true)
            setTouchExplorationEnabled(true)
        }
        showMatch()
        give(rune)
        assertThat(engine.spokenTextList).isEmpty()
    }
}

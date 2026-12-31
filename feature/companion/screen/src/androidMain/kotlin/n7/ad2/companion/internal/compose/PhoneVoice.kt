package n7.ad2.companion.internal.compose

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.accessibility.AccessibilityManager
import java.util.Locale

/** The engine of the system takes a moment to start: what is said before that is not heard. */
internal class PhoneVoice(private val context: Context, private val language: String) : Voice {

    private val audio = context.getSystemService(AudioManager::class.java)
    private val accessibility = context.getSystemService(AccessibilityManager::class.java)

    /** As the words of a navigator: they are heard on a silent phone too, music is quieter meanwhile. */
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(attributes).build()
    private var engine: TextToSpeech? = null
    private var hasLanguage = false

    override val isScreenReaderOn: Boolean get() = accessibility.isTouchExplorationEnabled

    override fun start() {
        engine = TextToSpeech(context) { status -> if (status == TextToSpeech.SUCCESS) engine?.let(::prepare) }
    }

    private fun prepare(engine: TextToSpeech) {
        engine.setAudioAttributes(attributes)
        engine.setOnUtteranceProgressListener(end)
        hasLanguage = engine.setLanguage(Locale.forLanguageTag(language)) >= TextToSpeech.LANG_AVAILABLE
    }

    override fun say(words: String) {
        // a call is more important
        if (!hasLanguage || audio.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return
        if (engine?.speak(words, TextToSpeech.QUEUE_FLUSH, null, words) != TextToSpeech.SUCCESS) letGo()
    }

    override fun stop() {
        hasLanguage = false
        engine?.shutdown()
        engine = null
        letGo()
    }

    private fun letGo() {
        audio.abandonAudioFocusRequest(focus)
    }

    private val end = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) = Unit
        override fun onDone(utteranceId: String?) = letGo()
        override fun onStop(utteranceId: String?, interrupted: Boolean) = letGo()

        @Deprecated("The system still asks for it")
        override fun onError(utteranceId: String?) = letGo()
    }
}

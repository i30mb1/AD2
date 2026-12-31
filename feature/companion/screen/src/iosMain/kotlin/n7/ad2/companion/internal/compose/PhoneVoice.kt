package n7.ad2.companion.internal.compose

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCSignatureOverride
import platform.AVFAudio.*
import platform.UIKit.UIAccessibilityIsVoiceOverRunning
import platform.darwin.NSObject

@OptIn(ExperimentalForeignApi::class)
internal class PhoneVoice(private val language: String) : Voice {

    private val session = AVAudioSession.sharedInstance()
    private var synthesizer: AVSpeechSynthesizer? = null

    /** The synthesizer does not keep it. */
    private val end = SpeechEnd(::letGo)

    override val isScreenReaderOn: Boolean get() = UIAccessibilityIsVoiceOverRunning()

    override fun start() {
        synthesizer = AVSpeechSynthesizer().apply { delegate = end }
    }

    override fun say(words: String) {
        val synthesizer = synthesizer ?: return
        val voice = AVSpeechSynthesisVoice.voiceWithLanguage(language) ?: return
        // it was asked for: it is heard with the ring switch off too, music is quieter meanwhile
        session.setCategory(AVAudioSessionCategoryPlayback, withOptions = AVAudioSessionCategoryOptionMixWithOthers or AVAudioSessionCategoryOptionDuckOthers, error = null)
        // a call is more important
        if (!session.setActive(true, error = null)) return
        synthesizer.speakUtterance(AVSpeechUtterance(string = words).apply { this.voice = voice })
    }

    override fun stop() {
        val isInTheMiddle = synthesizer?.speaking == true
        synthesizer?.stopSpeakingAtBoundary(AVSpeechBoundary.AVSpeechBoundaryImmediate)
        synthesizer = null
        // nobody tells the end of these words any more
        if (isInTheMiddle) letGo()
    }

    private fun letGo() {
        session.setActive(false, withOptions = AVAudioSessionSetActiveOptionNotifyOthersOnDeactivation, error = null)
    }
}

private class SpeechEnd(private val onEnd: () -> Unit) : NSObject(), AVSpeechSynthesizerDelegateProtocol {

    @ObjCSignatureOverride
    override fun speechSynthesizer(synthesizer: AVSpeechSynthesizer, didFinishSpeechUtterance: AVSpeechUtterance) = onEnd()

    @ObjCSignatureOverride
    override fun speechSynthesizer(synthesizer: AVSpeechSynthesizer, didCancelSpeechUtterance: AVSpeechUtterance) = onEnd()
}

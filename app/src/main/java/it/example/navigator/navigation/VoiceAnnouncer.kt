package it.example.navigator.navigation

import android.content.Context
import android.media.AudioAttributes
import android.speech.tts.TextToSpeech
import java.util.Locale

/** Voce italiana tramite il motore Text-to-Speech del telefono (nessun costo, nessun server). */
class VoiceAnnouncer(context: Context, onReady: (available: Boolean) -> Unit) {
    private var ready = false
    private var tts: TextToSpeech? = null

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            val engine = tts
            ready = status == TextToSpeech.SUCCESS && engine != null &&
                engine.setLanguage(Locale.ITALIAN) >= TextToSpeech.LANG_AVAILABLE
            if (ready) {
                engine?.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
            }
            onReady(ready)
        }
    }

    fun speak(text: String) {
        if (ready) tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "navigo")
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        ready = false
    }
}

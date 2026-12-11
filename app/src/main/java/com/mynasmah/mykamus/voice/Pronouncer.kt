package com.mynasmah.mykamus.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner

/**
 * Speaks a word aloud with the device's text-to-speech engine. It is created for a screen and shuts the engine down with
 * the screen's lifecycle; the engine starts the first time a word is spoken, not when the screen opens.
 *
 * [onUnavailable] is called (on the main thread) when the engine is missing or has no voice for the language, so the
 * screen can say so instead of staying silent.
 */
class Pronouncer(
    context: Context,
    owner: LifecycleOwner,
    private val onUnavailable: (language: String) -> Unit,
) : DefaultLifecycleObserver {

    private val appContext = context.applicationContext
    private var engine: TextToSpeech? = null
    private var ready = false
    private var pending: Pair<String, String>? = null

    init {
        owner.lifecycle.addObserver(this)
    }

    fun speak(text: String, language: String) {
        if (text.isBlank()) return
        val tts = engine
        if (tts == null) {
            pending = text to language
            start()
        } else if (ready) {
            say(tts, text, language)
        } else {
            pending = text to language
        }
    }

    private fun start() {
        engine = TextToSpeech(appContext) { status ->
            ready = status == TextToSpeech.SUCCESS
            val queued = pending
            pending = null
            val tts = engine
            if (!ready || tts == null) {
                queued?.let { onUnavailable(it.second) }
            } else if (queued != null) {
                say(tts, queued.first, queued.second)
            }
        }
    }

    private fun say(tts: TextToSpeech, text: String, language: String) {
        val locale = SpeechLocales.speechLocale(language)
        val support = tts.setLanguage(locale)
        if (support == TextToSpeech.LANG_MISSING_DATA || support == TextToSpeech.LANG_NOT_SUPPORTED) {
            onUnavailable(language)
            return
        }
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit
            override fun onDone(utteranceId: String?) = Unit
            @Deprecated("Deprecated in Java") override fun onError(utteranceId: String?) = Unit
        })
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "mykamus-word")
    }

    override fun onDestroy(owner: LifecycleOwner) {
        engine?.stop()
        engine?.shutdown()
        engine = null
        ready = false
        pending = null
    }
}

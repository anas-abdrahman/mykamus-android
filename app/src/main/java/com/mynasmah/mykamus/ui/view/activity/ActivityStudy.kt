package com.mynasmah.mykamus.ui.view.activity

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.ui.designsystem.setComposeScreen
import com.mynasmah.mykamus.ui.screens.StudyActions
import com.mynasmah.mykamus.ui.screens.StudyScreen
import com.mynasmah.mykamus.utils.Constants
import com.mynasmah.mykamus.utils.FontPrefs
import com.mynasmah.mykamus.utils.setupEdgeToEdge
import com.mynasmah.mykamus.voice.Pronouncer
import dagger.hilt.android.AndroidEntryPoint

/** Flashcards over the favorites of one language. */
@AndroidEntryPoint
class ActivityStudy : AppCompatActivity() {

    private val viewModel: StudyViewModel by viewModels()

    /** The phone's own speech screen: the app hears no audio and needs no microphone permission. */
    private val heard = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val texts = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
        val sure = result.data?.getFloatArrayExtra(RecognizerIntent.EXTRA_CONFIDENCE_SCORES)?.toList()
        if (result.resultCode == RESULT_OK && texts != null) viewModel.heard(texts, sure)
    }

    private fun listen() {
        // An Arabic word is answered in Malay; a Malay or English word is answered in Arabic.
        val spoken = if (viewModel.language == Constants.AR) "ms-MY" else "ar-SA"
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, spoken)
                .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
        try {
            heard.launch(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, R.string.study_no_speech, Toast.LENGTH_LONG).show()
        }
    }

    public override fun onCreate(savedInstanceState: Bundle?) {

        setupEdgeToEdge(darkHeader = false)
        super.onCreate(savedInstanceState)

        val pronouncer = Pronouncer(this, this) { Toast.makeText(this, R.string.speak_unavailable, Toast.LENGTH_LONG).show() }
        val scale = FontPrefs.baseSp(this) / FontPrefs.MEDIUM

        val actions = StudyActions(
                onBack = { finish() },
                onFlip = viewModel::flip,
                onAnswer = viewModel::answer,
                onPractiseAnyway = viewModel::practiseAnyway,
                onSpeak = { text, language -> pronouncer.speak(text, language.text) },
                onLevel = viewModel::setLevel,
                onChoose = viewModel::choose,
                onCheck = viewModel::check,
                onSay = ::listen,
                onNext = viewModel::next,
                onTimeUp = viewModel::timeUp,
        )

        setComposeScreen {
            val state by viewModel.state.collectAsStateWithLifecycle()
            StudyScreen(state, viewModel.language, scale, actions)
        }
    }

    companion object {
        fun intent(context: Context, language: String): Intent =
                Intent(context, ActivityStudy::class.java).putExtra(Constants.EXTRA_BAHASA, language)
    }
}

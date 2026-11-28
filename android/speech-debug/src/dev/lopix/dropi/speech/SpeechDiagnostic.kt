package dev.lopix.dropi.speech

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognitionSupport
import android.speech.RecognitionSupportCallback
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import java.util.Locale

enum class RecognizerMode(val label: String) {
    DEFAULT("Default"), ON_DEVICE("On-device"),
}

@Composable
fun rememberSpeechDiagnostic(): Pair<SpeechDiagnostic, (RecognizerMode) -> Unit> {
    val activity = checkNotNull(LocalActivity.current)
    val lifecycle = (activity as LifecycleOwner).lifecycle
    val diagnostic = remember(activity) { SpeechDiagnostic(activity) }
    var pendingMode by remember { mutableStateOf<RecognizerMode?>(null) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val mode = pendingMode
        pendingMode = null
        if (granted && mode != null) diagnostic.listen(mode)
        if (!granted) diagnostic.permissionDenied()
    }
    DisposableEffect(lifecycle, diagnostic) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) diagnostic.stop()
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            diagnostic.stop()
        }
    }
    return diagnostic to { mode ->
        if (activity.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            diagnostic.listen(mode)
        } else {
            pendingMode = mode
            permission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
}

class SpeechDiagnostic(private val context: Context) {
    val defaultAvailable = SpeechRecognizer.isRecognitionAvailable(context)
    val onDeviceAvailable = SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
    val canCheckLanguages = Build.VERSION.SDK_INT >= 33 && (defaultAvailable || onDeviceAvailable)

    private val locale = context.resources.configuration.locales[0]
    val language: String = locale.toLanguageTag()
    var status by mutableStateOf("Say a short test phrase.")
        private set
    var partial by mutableStateOf<String?>(null)
        private set
    var transcript by mutableStateOf<String?>(null)
        private set
    var support by mutableStateOf(emptyList<String>())
        private set
    var busy by mutableStateOf(false)
        private set

    private val handler = Handler(Looper.getMainLooper())
    private val timeout = Runnable { finish("No response before timeout.") }
    private var recognizer: SpeechRecognizer? = null

    fun listen(mode: RecognizerMode) {
        if (busy) return
        val session = open(mode) ?: return
        partial = null
        transcript = null
        status = "${mode.label}: starting…"
        try {
            session.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    if (recognizer === session) status = "${mode.label}: listening…"
                }

                override fun onPartialResults(results: Bundle?) {
                    if (recognizer === session) results.firstTranscript()?.let { partial = it }
                }

                override fun onResults(results: Bundle?) {
                    if (recognizer !== session) return
                    transcript = results.firstTranscript()
                    val partialStatus = if (partial == null) "no partial text" else "partial text received"
                    val finalStatus = if (transcript == null) "no final text" else "final text received"
                    finish("${mode.label}: $finalStatus, $partialStatus.")
                }

                override fun onError(error: Int) {
                    if (recognizer === session) finish("${mode.label}: ${errorLabel(error)} ($error).")
                }

                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() = Unit
                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
            session.startListening(request())
        } catch (_: RuntimeException) {
            finish("${mode.label}: could not start recognition.")
        }
    }

    fun checkLanguages() {
        if (!canCheckLanguages || busy || Build.VERSION.SDK_INT < 33) return
        val mode = if (onDeviceAvailable) RecognizerMode.ON_DEVICE else RecognizerMode.DEFAULT
        support = emptyList()
        val session = open(mode) ?: return
        status = "${mode.label}: checking languages…"
        checkLanguages(session, mode)
    }

    @RequiresApi(33)
    private fun checkLanguages(session: SpeechRecognizer, mode: RecognizerMode) {
        try {
            session.checkRecognitionSupport(request(), context.mainExecutor, object : RecognitionSupportCallback {
                override fun onSupportResult(result: RecognitionSupport) {
                    if (recognizer !== session) return
                    support = listOf(
                        languageSummary("Installed", result.installedOnDeviceLanguages),
                        languageSummary("Pending", result.pendingOnDeviceLanguages),
                        languageSummary("Needs download", result.supportedOnDeviceLanguages),
                        languageSummary("Online", result.onlineLanguages),
                    )
                    finish("${mode.label}: language report for $language.")
                }

                override fun onError(error: Int) {
                    if (recognizer === session) finish("${mode.label}: language report unavailable ($error).")
                }
            })
        } catch (_: RuntimeException) {
            finish("${mode.label}: language report unavailable.")
        }
    }

    fun permissionDenied() {
        status = "Microphone permission is required for the speech test."
    }

    fun stop() {
        if (busy) finish("Speech check stopped.")
    }

    private fun open(mode: RecognizerMode): SpeechRecognizer? = try {
        val session = when (mode) {
            RecognizerMode.DEFAULT -> if (defaultAvailable) SpeechRecognizer.createSpeechRecognizer(context) else null
            RecognizerMode.ON_DEVICE -> if (onDeviceAvailable) SpeechRecognizer.createOnDeviceSpeechRecognizer(context) else null
        }
        if (session == null) {
            status = "${mode.label}: recognizer unavailable."
        } else {
            recognizer = session
            busy = true
            handler.postDelayed(timeout, 20_000)
        }
        session
    } catch (_: RuntimeException) {
        status = "${mode.label}: recognizer unavailable."
        null
    }

    private fun finish(message: String) {
        handler.removeCallbacks(timeout)
        val session = recognizer
        recognizer = null
        busy = false
        status = message
        session?.destroy()
    }

    private fun request() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
        .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)

    private fun languageSummary(label: String, languages: List<String>): String {
        val matches = languages.filter { Locale.forLanguageTag(it).language == locale.language }
        return "$label (${languages.size}): ${matches.joinToString().ifEmpty { "no matching language" }}"
    }

    private fun Bundle?.firstTranscript(): String? = this?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
        ?.firstOrNull { it.isNotBlank() }

    private fun errorLabel(error: Int): String = when (error) {
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "network error"
        SpeechRecognizer.ERROR_NO_MATCH -> "no speech match"
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "no speech heard"
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "microphone permission denied"
        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED -> "language unsupported"
        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> "language unavailable"
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "recognizer busy"
        else -> "recognition error"
    }
}

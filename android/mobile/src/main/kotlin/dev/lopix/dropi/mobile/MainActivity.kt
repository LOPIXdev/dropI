package dev.lopix.dropi.mobile

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.lopix.dropi.nativecapture.NativeRuntime
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val runtime by lazy { NativeRuntime.get(applicationContext) }
    private val workspace by viewModels<MobileWorkspace> {
        viewModelFactory { initializer { MobileWorkspace(runtime.connections, runtime) } }
    }
    private val speech by lazy { AndroidSpeech(this, workspace) }
    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val attempt = workspace.voice ?: return@registerForActivityResult
        if (granted) speech.start(attempt)
        else workspace.voiceFailed(attempt.draft.id, "Microphone access is needed to speak. You can type instead.")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DropIApp(workspace, ::startSpeech, speech::finish, ::cancelSpeech)
        }
    }

    override fun onStop() {
        speech.cancel()
        super.onStop()
    }

    override fun onStart() {
        super.onStart()
        lifecycleScope.launch { runtime.resume() }
    }

    private fun startSpeech(useSystem: Boolean) {
        val engine = speech.selectEngine(useSystem)
        if (engine == null) {
            workspace.voiceUnavailable()
            return
        }
        val attempt = workspace.beginVoice(engine) ?: return
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            speech.start(attempt)
        } else {
            permission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun cancelSpeech() {
        speech.cancel()
        workspace.voice?.let { workspace.voiceFailed(it.draft.id, "Speech canceled. You can type or try again.") }
    }
}

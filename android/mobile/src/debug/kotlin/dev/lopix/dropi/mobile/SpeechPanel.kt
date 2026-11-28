package dev.lopix.dropi.mobile

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import dev.lopix.dropi.speech.RecognizerMode
import dev.lopix.dropi.speech.rememberSpeechDiagnostic

@Composable
internal fun SpeechPanel() {
    val (speech, record) = rememberSpeechDiagnostic()
    var typedText by remember { mutableStateOf("") }

    Text("Speech diagnostic", style = MaterialTheme.typography.titleLarge)
    Text("Language: ${speech.language}")
    Text("Default: ${if (speech.defaultAvailable) "available" else "unavailable"}")
    Text("On-device: ${if (speech.onDeviceAvailable) "available" else "unavailable"}")
    Button(onClick = { record(RecognizerMode.DEFAULT) }, enabled = speech.defaultAvailable && !speech.busy) {
        Text("Test default")
    }
    Button(onClick = { record(RecognizerMode.ON_DEVICE) }, enabled = speech.onDeviceAvailable && !speech.busy) {
        Text("Test on-device")
    }
    if (speech.canCheckLanguages) {
        Button(onClick = speech::checkLanguages, enabled = !speech.busy) { Text("Check languages") }
    }
    if (speech.busy) Button(onClick = speech::stop) { Text("Stop") }
    Text(speech.status)
    speech.support.forEach { Text(it) }
    speech.partial?.let { Text("Partial: $it") }
    speech.transcript?.let { Text("Final: $it") }
    OutlinedTextField(
        value = typedText,
        onValueChange = { typedText = it },
        modifier = Modifier.fillMaxWidth(),
        label = { Text("Type a test thought") },
        supportingText = { Text("This diagnostic field stays on this screen.") },
    )
}

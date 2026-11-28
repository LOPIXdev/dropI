package dev.lopix.dropi.wear

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.ScalingLazyListScope
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import dev.lopix.dropi.speech.RecognizerMode
import dev.lopix.dropi.speech.rememberSpeechDiagnostic

@Composable
internal fun speechPanelItems(): ScalingLazyListScope.() -> Unit {
    val (speech, record) = rememberSpeechDiagnostic()
    var typedText by remember { mutableStateOf("") }
    var systemResult by remember { mutableStateOf<String?>(null) }
    val systemSpeech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val transcript = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull { it.isNotBlank() }
        systemResult = when {
            result.resultCode == Activity.RESULT_CANCELED -> "System speech canceled."
            result.resultCode != Activity.RESULT_OK -> "System speech returned an error (${result.resultCode})."
            transcript == null -> "System speech returned no text."
            else -> "System final: $transcript"
        }
    }

    return {
        item { Text("Speech diagnostic", style = MaterialTheme.typography.titleSmall) }
        item { Text("Language: ${speech.language}") }
        item { Text("Default: ${if (speech.defaultAvailable) "available" else "unavailable"}") }
        item { Text("On-device: ${if (speech.onDeviceAvailable) "available" else "unavailable"}") }
        item {
            Button(
                onClick = { record(RecognizerMode.DEFAULT) },
                label = { Text("Test default") },
                enabled = speech.defaultAvailable && !speech.busy,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            Button(
                onClick = { record(RecognizerMode.ON_DEVICE) },
                label = { Text("Test on-device") },
                enabled = speech.onDeviceAvailable && !speech.busy,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            Button(
                onClick = {
                    systemResult = null
                    val request = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, speech.language)
                    try {
                        systemSpeech.launch(request)
                    } catch (_: ActivityNotFoundException) {
                        systemResult = "System speech activity unavailable."
                    }
                },
                label = { Text("System speech") },
                enabled = !speech.busy,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        systemResult?.let { result -> item { Text(result) } }
        if (speech.canCheckLanguages) {
            item {
                Button(
                    onClick = speech::checkLanguages,
                    label = { Text("Check languages") },
                    enabled = !speech.busy,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        if (speech.busy) item { Button(onClick = speech::stop, label = { Text("Stop") }) }
        item { Text(speech.status) }
        speech.support.forEach { line -> item { Text(line) } }
        speech.partial?.let { partial -> item { Text("Partial: $partial") } }
        speech.transcript?.let { transcript -> item { Text("Final: $transcript") } }
        item {
            val colors = MaterialTheme.colorScheme
            BasicTextField(
                value = typedText,
                onValueChange = { typedText = it },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .background(colors.surfaceContainer, RoundedCornerShape(12.dp)).padding(10.dp)
                    .semantics { contentDescription = "Type a test thought" },
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface),
                cursorBrush = SolidColor(colors.primary),
                singleLine = true,
                decorationBox = { field ->
                    if (typedText.isEmpty()) Text("Type a test thought", color = colors.onSurfaceVariant)
                    field()
                },
            )
        }
    }
}

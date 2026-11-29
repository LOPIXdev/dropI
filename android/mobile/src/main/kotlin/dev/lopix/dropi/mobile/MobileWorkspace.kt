package dev.lopix.dropi.mobile

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.lopix.dropi.core.CaptureApi
import dev.lopix.dropi.core.CaptureApiException
import dev.lopix.dropi.core.CaptureDraft
import dev.lopix.dropi.core.CaptureRecord
import java.io.IOException
import java.net.ProtocolException
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal enum class SpeechEngine { ON_DEVICE, SYSTEM }

internal enum class VoicePhase(val label: String) {
    PERMISSION("Waiting for microphone…"), STARTING("Starting speech…"),
    LISTENING("Listening…"), TRANSCRIBING("Preparing transcript…"),
}

internal data class VoiceAttempt(
    val draft: CaptureDraft,
    val engine: SpeechEngine,
    val phase: VoicePhase = VoicePhase.PERMISSION,
    val partial: String? = null,
)

internal data class InboxEdit(val id: UUID, val text: String)

internal class MobileWorkspace(
    private val store: ConnectionStore,
    private val allowDebugHttp: Boolean = BuildConfig.DEBUG,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val beginDraft: () -> CaptureDraft = { CaptureDraft.begin() },
) : ViewModel() {
    private val queue = SessionCaptureQueue()
    private val failures = mutableMapOf<UUID, Pair<String, Boolean>>()
    private var queuedDestination: String? = null
    private var client: CaptureApi? = null

    var busy by mutableStateOf(false)
        private set
    var url by mutableStateOf<String?>(null)
        private set
    var settingsStatus by mutableStateOf<String?>(null)
        private set
    var editor by mutableStateOf(CaptureEditor())
        private set
    var voice by mutableStateOf<VoiceAttempt?>(null)
        private set
    var voiceError by mutableStateOf<String?>(null)
        private set
    var offerSystemSpeech by mutableStateOf(false)
        private set
    var pending by mutableStateOf(emptyList<PendingCapture>())
        private set
    var captureStatus by mutableStateOf<String?>(null)
        private set
    var records by mutableStateOf<List<CaptureRecord>?>(null)
        private set
    var inboxError by mutableStateOf<String?>(null)
        private set
    var edit by mutableStateOf<InboxEdit?>(null)
        private set

    init {
        work {
            storeAction("Could not read the saved connection. Enter it again.") {
                withContext(io) { store.load() }?.let(::connect)
            }
        }
    }

    fun changeText(text: String) {
        if (voice != null) return
        val draft = editor.draft ?: if (text.isEmpty()) null else beginDraft()
        editor = editor.copy(draft = draft, text = text)
        captureStatus = null
        voiceError = null
    }

    fun clearDraft() {
        editor = CaptureEditor()
        voiceError = null
        offerSystemSpeech = false
    }

    fun beginVoice(engine: SpeechEngine): VoiceAttempt? {
        if (voice != null || editor.text.isNotEmpty() || editor.original != null) return null
        return VoiceAttempt(beginDraft(), engine).also {
            voice = it
            editor = CaptureEditor()
            voiceError = null
            captureStatus = null
            offerSystemSpeech = false
        }
    }

    fun voicePhase(id: UUID, phase: VoicePhase) {
        voice = voice?.let { if (it.draft.id == id) it.copy(phase = phase) else it }
    }

    fun voicePartial(id: UUID, text: String) {
        voice = voice?.let { if (it.draft.id == id) it.copy(partial = text) else it }
    }

    fun voiceResult(id: UUID, text: String?) {
        val attempt = voice?.takeIf { it.draft.id == id } ?: return
        voice = null
        if (text == null || !validText(text)) {
            voiceError = "No usable transcript. Try again or type your thought."
            offerSystemSpeech = attempt.engine == SpeechEngine.ON_DEVICE
            return
        }
        editor = CaptureEditor(attempt.draft, text, text)
    }

    fun voiceFailed(id: UUID, message: String, canTrySystem: Boolean = false) {
        val attempt = voice?.takeIf { it.draft.id == id } ?: return
        voice = null
        voiceError = message
        offerSystemSpeech = canTrySystem && attempt.engine == SpeechEngine.ON_DEVICE
    }

    fun voiceUnavailable() {
        voiceError = "Speech recognition is unavailable. You can still type your thought."
    }

    fun saveDraft() = work {
        val payload = editor.payload() ?: return@work
        queue.enqueue(payload)
        clearDraft()
        updatePending()
        if (client == null) {
            captureStatus = "Pending in this session."
        } else {
            send(pending.filter { it.payload.id == payload.id })
        }
    }

    fun retryPending() = work { send(pending.filterNot(PendingCapture::terminal)) }

    fun discardPending(id: UUID) = work {
        queue.discard(id)
        failures.remove(id)
        updatePending()
        captureStatus = "Pending copy discarded."
    }

    private suspend fun send(items: List<PendingCapture>) {
        val api = client
        val destination = url
        if (api == null || destination == null) {
            captureStatus = "Set up a connection to sync."
            return
        }
        if (items.isEmpty()) return
        queuedDestination = destination
        captureStatus = "Syncing…"
        var failureMessage: String? = null
        for (item in items) {
            val capture = item.payload
            try {
                val record = withContext(io) { api.create(capture) }
                queue.acknowledge(capture.id)
                failures.remove(capture.id)
                records = records?.let { listOf(record) + it.filterNot { saved -> saved.id == record.id } }
            } catch (error: IOException) {
                val terminal = error is CaptureApiException && error.status in setOf(409, 413, 422)
                val message = apiMessage(error)
                failureMessage = message
                failures[capture.id] = message to terminal
                if (!terminal) break
            }
        }
        updatePending()
        captureStatus = failureMessage?.let { "Sync error. $it" } ?: "Synced"
    }

    private suspend fun updatePending() {
        pending = queue.pending().map { payload ->
            val failure = failures[payload.id]
            PendingCapture(payload, failure?.first, failure?.second ?: false)
        }
        if (pending.isEmpty()) queuedDestination = null
    }

    fun saveConnection(address: String, token: String, onSaved: () -> Unit = {}) = work {
        settingsStatus = null
        val destination = address.trim().removeSuffix("/")
        val connection = try {
            DeviceConnection(destination, token.trim(), allowDebugHttp)
        } catch (error: IllegalArgumentException) {
            settingsStatus = error.message ?: "Check the API URL and device token."
            return@work
        }
        if (queuedDestination != null && destination != queuedDestination) {
            settingsStatus = "Sync or discard the pending drops before changing the API URL."
            return@work
        }
        storeAction("Could not save the connection. Try again.") {
            withContext(io) { store.save(connection) }
            connect(connection)
            settingsStatus = "Connection saved."
            onSaved()
        }
    }

    fun forgetConnection() = work {
        storeAction("Could not remove the saved connection. Try again.") {
            withContext(io) { store.forget() }
            url = null
            client = null
            records = null
            edit = null
            inboxError = null
            settingsStatus = "Connection removed."
        }
    }

    private fun connect(connection: DeviceConnection) {
        if (url != connection.url) edit = null
        client = connection.client()
        url = connection.url
        records = null
        inboxError = null
    }

    fun refreshInbox() = inboxRequest { api ->
        records = withContext(io) { api.list() }
    }

    fun startEdit(record: CaptureRecord) {
        if (edit?.id != record.id) edit = InboxEdit(record.id, record.text)
        inboxError = null
    }

    fun changeEdit(text: String) {
        edit = edit?.copy(text = text)
    }

    fun cancelEdit() {
        edit = null
        inboxError = null
    }

    fun saveEdit(record: CaptureRecord) = inboxRequest { api ->
        val text = edit?.takeIf { it.id == record.id }?.text?.takeIf(::validText) ?: return@inboxRequest
        val updated = withContext(io) { api.edit(record.id, text) }
        if (updated.copy(text = record.text) != record || updated.text != text) {
            throw ProtocolException("Unexpected edit response.")
        }
        records = records?.map { if (it.id == record.id) updated else it }
        edit = null
    }

    fun deleteRecord(record: CaptureRecord, onDeleted: () -> Unit) = inboxRequest { api ->
        withContext(io) { api.delete(record.id) }
        records = records?.filterNot { it.id == record.id }
        if (edit?.id == record.id) edit = null
        onDeleted()
    }

    fun clearInboxError() { inboxError = null }

    private fun inboxRequest(action: suspend (CaptureApi) -> Unit) = work {
        val api = client ?: return@work
        inboxError = null
        try {
            action(api)
        } catch (error: IOException) {
            inboxError = apiMessage(error)
        }
    }

    private fun apiMessage(error: IOException): String {
        if (error is CaptureApiException) {
            return when (error.status) {
                401, 403 -> {
                    records = null
                    inboxError = "Access denied. Check the device token in Connection."
                    checkNotNull(inboxError)
                }
                404 -> "This drop is no longer in the inbox. Refresh to update the list."
                409 -> if (error.detail == "capture_deleted") "This drop was deleted on the server."
                    else "The server already has a different drop with this ID."
                413, 422 -> "The server rejected this text or capture data."
                else -> "The server could not complete the request. Try again."
            }
        }
        return if (error is ProtocolException) "Could not verify the server response. Try again."
        else "Could not reach the API. Check your connection and try again."
    }

    private suspend fun storeAction(message: String, action: suspend () -> Unit) {
        try {
            action()
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            settingsStatus = message
        }
    }

    private fun work(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            try {
                action()
            } finally {
                busy = false
            }
        }
    }
}

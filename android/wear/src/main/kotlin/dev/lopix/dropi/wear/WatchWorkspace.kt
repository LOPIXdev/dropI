package dev.lopix.dropi.wear

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.lopix.dropi.core.CaptureApi
import dev.lopix.dropi.core.CaptureApiException
import dev.lopix.dropi.core.CaptureCreate
import dev.lopix.dropi.core.CaptureDraft
import dev.lopix.dropi.core.CaptureQueue
import dev.lopix.dropi.core.CaptureSource
import dev.lopix.dropi.core.InputType
import java.io.IOException
import java.net.ProtocolException
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class InputAttempt(val draft: CaptureDraft, val type: InputType)

internal data class WatchReview(val input: InputAttempt, val raw: String, val text: String) {
    fun payload() = input.draft.payload(CaptureSource.WEAR, input.type, raw, text.takeUnless { it == raw })
}

internal data class WatchNotice(val text: String, val error: Boolean = false)

internal fun validWatchText(text: String): Boolean {
    if (text.codePointCount(0, text.length) > 10_000) return false
    var hasContent = false
    for (point in text.codePoints().toArray()) {
        if (point in 0xD800..0xDFFF) return false
        if (!Character.isWhitespace(point) && !Character.isSpaceChar(point) && point != 0x85) hasContent = true
    }
    return hasContent
}

internal class WatchWorkspace(
    private val store: WatchConnectionStore,
    private val allowDebugHttp: Boolean = BuildConfig.DEBUG,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val beginDraft: () -> CaptureDraft = { CaptureDraft.begin() },
) : ViewModel() {
    private val queue = WatchSessionQueue()
    private val rejected = mutableSetOf<UUID>()
    private var queuedDestination: String? = null
    private var client: CaptureApi? = null

    var busy by mutableStateOf(false)
        private set
    var url by mutableStateOf<String?>(null)
        private set
    var connectionNotice by mutableStateOf<WatchNotice?>(null)
        private set
    var connectionAddress by mutableStateOf("")
        private set
    var connectionToken by mutableStateOf("")
        private set
    var notice by mutableStateOf<WatchNotice?>(null)
        private set
    var activeInput by mutableStateOf<InputAttempt?>(null)
        private set
    var inlineText by mutableStateOf(false)
        private set
    var inlineDraft by mutableStateOf("")
        private set
    var review by mutableStateOf<WatchReview?>(null)
        private set
    var pendingCount by mutableStateOf(0)
        private set
    var retryableCount by mutableStateOf(0)
        private set

    init {
        work {
            storeAction("Enter the connection again.") {
                withContext(io) { store.load() }?.let(::connect)
            }
        }
    }

    fun startInput(type: InputType): Boolean {
        if (activeInput != null || review != null) return false
        activeInput = InputAttempt(beginDraft(), type)
        notice = null
        return true
    }

    fun receiveInput(type: InputType, text: String?) {
        val attempt = activeInput?.takeIf { it.type == type } ?: return
        activeInput = null
        inlineText = false
        inlineDraft = ""
        if (text == null || !validWatchText(text)) {
            val message = if (type == InputType.VOICE) "No usable transcript. Try again or type."
            else "Enter some text and try again."
            notice = WatchNotice(message, error = true)
            return
        }
        review = WatchReview(attempt, raw = text, text = text)
    }

    fun endInput(type: InputType, message: String, error: Boolean = false) {
        if (activeInput?.type != type) return
        activeInput = null
        inlineText = false
        inlineDraft = ""
        notice = WatchNotice(message, error)
    }

    fun useInlineText() {
        if (activeInput?.type == InputType.TEXT) inlineText = true
    }

    fun changeInlineText(text: String) {
        inlineDraft = text
    }

    fun changeReview(text: String) {
        review = review?.copy(text = text)
    }

    fun cancelReview() {
        review = null
        notice = WatchNotice("Draft canceled.")
    }

    fun saveReview() = work {
        val draft = review?.takeIf { validWatchText(it.text) } ?: return@work
        val payload = draft.payload()
        queue.enqueue(payload)
        review = null
        updatePending()
        if (client == null) notice = WatchNotice("Pending on watch")
        else send(listOf(payload))
    }

    fun retryPending() = work { send(queue.pending().filterNot { it.id in rejected }) }

    fun discardPending() = work {
        queue.discardAll()
        rejected.clear()
        updatePending()
        notice = WatchNotice("Pending copies discarded.")
    }

    fun openConnection() {
        connectionAddress = url.orEmpty()
        connectionToken = ""
    }

    fun changeConnectionAddress(address: String) {
        connectionAddress = address
    }

    fun changeConnectionToken(token: String) {
        connectionToken = token
    }

    fun closeConnection() {
        connectionAddress = ""
        connectionToken = ""
        connectionNotice = null
    }

    fun saveConnection(address: String, token: String, onSaved: () -> Unit) = work {
        connectionNotice = null
        val destination = address.trim().removeSuffix("/")
        val connection = try {
            WatchConnection(destination, token.trim(), allowDebugHttp)
        } catch (error: IllegalArgumentException) {
            connectionNotice = WatchNotice(error.message ?: "Check the URL and token.", error = true)
            return@work
        }
        if (queuedDestination != null && queuedDestination != destination) {
            connectionNotice = WatchNotice("Sync or discard pending drops before changing the URL.", error = true)
            return@work
        }
        storeAction("Could not save connection.") {
            withContext(io) { store.save(connection) }
            connect(connection)
            notice = WatchNotice("Connection saved.")
            onSaved()
        }
    }

    fun forgetConnection(onForgotten: () -> Unit) = work {
        storeAction("Could not remove connection.") {
            withContext(io) { store.forget() }
            url = null
            client = null
            notice = WatchNotice("Connection removed.")
            onForgotten()
        }
    }

    private fun connect(connection: WatchConnection) {
        client = connection.client()
        url = connection.url
        connectionNotice = null
    }

    private suspend fun send(items: List<CaptureCreate>) {
        val api = client ?: return
        if (items.isEmpty()) return
        queuedDestination = url
        notice = WatchNotice("Syncing…")
        var failure: String? = null
        for (payload in items) {
            try {
                withContext(io) { api.create(payload) }
                queue.acknowledge(payload.id)
            } catch (error: IOException) {
                failure = syncError(error)
                if (error is CaptureApiException && error.status in setOf(409, 413, 422)) {
                    rejected.add(payload.id)
                } else {
                    break
                }
            }
        }
        updatePending()
        notice = failure?.let { WatchNotice(it, error = true) } ?: WatchNotice("Synced")
    }

    private suspend fun updatePending() {
        val entries = queue.pending()
        pendingCount = entries.size
        retryableCount = entries.count { it.id !in rejected }
        if (entries.isEmpty()) queuedDestination = null
    }

    private fun syncError(error: IOException): String = when (error) {
        is CaptureApiException -> when (error.status) {
            401, 403 -> "Access denied. Check Connection."
            409 -> if (error.detail == "capture_deleted") "This drop was deleted." else "Drop ID conflict."
            413, 422 -> "Server rejected the drop."
            else -> "Server error. Retry sync."
        }
        is ProtocolException -> "Unconfirmed response. Retry sync."
        else -> "Could not connect. Retry sync."
    }

    private suspend fun storeAction(message: String, action: suspend () -> Unit) {
        try {
            action()
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            connectionNotice = WatchNotice(message, error = true)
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

/** Main-thread queue for the current process. S3.4 will provide durable storage. */
private class WatchSessionQueue : CaptureQueue {
    private val entries = linkedMapOf<UUID, CaptureCreate>()

    override suspend fun enqueue(capture: CaptureCreate) {
        val existing = entries[capture.id]
        require(existing == null || existing == capture) { "Capture ID already queued." }
        entries[capture.id] = capture
    }

    override suspend fun pending(): List<CaptureCreate> = entries.values.toList()

    override suspend fun acknowledge(id: UUID) {
        entries.remove(id)
    }

    fun discardAll() = entries.clear()
}

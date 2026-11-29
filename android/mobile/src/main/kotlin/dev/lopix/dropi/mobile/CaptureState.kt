package dev.lopix.dropi.mobile

import dev.lopix.dropi.core.CaptureCreate
import dev.lopix.dropi.core.CaptureDraft
import dev.lopix.dropi.core.CaptureQueue
import dev.lopix.dropi.core.CaptureRecord
import dev.lopix.dropi.core.CaptureSource
import dev.lopix.dropi.core.InputType
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

internal data class CaptureEditor(
    val draft: CaptureDraft? = null,
    val text: String = "",
    val original: String? = null,
) {
    fun payload(): CaptureCreate? {
        if (draft == null || !validText(text) || (original != null && !validText(original))) return null
        return if (original == null) draft.payload(CaptureSource.ANDROID, InputType.TEXT, text)
        else draft.payload(CaptureSource.ANDROID, InputType.VOICE, original, text)
    }
}

internal fun validText(text: String): Boolean {
    if (text.codePointCount(0, text.length) > 10_000) return false
    var hasContent = false
    for (point in text.codePoints().toArray()) {
        if (point in 0xD800..0xDFFF) return false
        if (!Character.isWhitespace(point) && !Character.isSpaceChar(point) && point != 0x85) hasContent = true
    }
    return hasContent
}

/** Session-only implementation. Its caller serializes operations on the main thread. */
internal class SessionCaptureQueue : CaptureQueue {
    private val entries = linkedMapOf<UUID, CaptureCreate>()

    override suspend fun enqueue(capture: CaptureCreate) {
        require(entries[capture.id].let { it == null || it == capture }) { "Capture ID already queued." }
        entries[capture.id] = capture
    }

    override suspend fun pending(): List<CaptureCreate> = entries.values.toList()

    override suspend fun acknowledge(id: UUID) {
        entries.remove(id)
    }

    fun discard(id: UUID) {
        entries.remove(id)
    }
}

internal data class PendingCapture(val payload: CaptureCreate, val error: String? = null, val terminal: Boolean = false)

private val captureTime = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH)
    .withZone(ZoneId.of("Europe/Istanbul"))

internal fun displayTime(instant: Instant): String = captureTime.format(instant)

internal fun inboxSessions(records: List<CaptureRecord>): List<List<CaptureRecord>> {
    val sorted = records.sortedWith(compareByDescending<CaptureRecord> { it.capturedAt }.thenBy { it.id.toString() })
    val sessions = mutableListOf<MutableList<CaptureRecord>>()
    var previous: Instant? = null
    for (record in sorted) {
        if (previous == null || Duration.between(record.capturedAt, previous) > Duration.ofMinutes(10)) {
            sessions.add(mutableListOf())
        }
        sessions.last().add(record)
        previous = record.capturedAt
    }
    return sessions
}

internal fun CaptureSource.label(): String = when (this) {
    CaptureSource.WEB -> "Web"
    CaptureSource.ANDROID -> "Android"
    CaptureSource.WEAR -> "Wear OS"
    CaptureSource.IOS_SHORTCUT -> "iOS Shortcut"
    CaptureSource.WINDOWS -> "Windows"
}

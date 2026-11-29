package dev.lopix.dropi.mobile

import androidx.lifecycle.viewModelScope
import dev.lopix.dropi.core.CaptureDraft
import dev.lopix.dropi.core.CaptureRecord
import dev.lopix.dropi.core.CaptureSource
import dev.lopix.dropi.core.InputType
import dev.lopix.dropi.nativecapture.ConnectionStore
import dev.lopix.dropi.nativecapture.DeviceConnection
import dev.lopix.dropi.nativecapture.FakeOutbox
import dev.lopix.dropi.nativecapture.QueueFailure
import dev.lopix.dropi.nativecapture.QueueSnapshot
import java.io.IOException
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MobileWorkspaceTest {
    private val captureTime = Instant.parse("2026-11-29T11:06:05.123456Z")
    private val id = UUID.fromString("c7f359e1-f25a-4b84-b05e-3758271c90d3")
    private val token = "t".repeat(43)
    private val raw = "  A thought 💡\n"

    @Test
    fun `local acceptance follows persistence and only an acknowledgement shows Synced`() = runTest {
        exercise { model, server, outbox ->
            val owner = DeviceConnection(checkNotNull(model.url), token, true)
            model.changeText("A")
            val started = model.editor.draft
            model.changeText(raw)
            outbox.enqueueError = IOException("fixture")
            model.saveDraft()
            advanceUntilIdle()
            assertTrue(model.pending.isEmpty())
            assertEquals(raw, model.editor.text)
            assertTrue(model.captureStatus.orEmpty().startsWith("Could not save"))
            outbox.enqueueError = null
            model.saveDraft()
            advanceUntilIdle()
            val saved = model.pending.single().payload
            assertEquals(started?.id, saved.id)
            assertEquals(started?.capturedAt, saved.capturedAt)
            assertEquals(raw, saved.rawText)
            assertEquals("Saved on device · Pending", model.captureStatus)
            assertEquals("", model.editor.text)
            assertEquals(0, server.requestCount)
            outbox.publish(owner, QueueSnapshot(lastSynced = saved.id))
            advanceUntilIdle()
            assertEquals("Synced", model.captureStatus)
        }
    }

    @Test
    fun `fake recognizer callbacks show partial then preserve first final transcript through review`() = runTest {
        exercise { model, server, _ ->
            val attempt = checkNotNull(model.beginVoice(SpeechEngine.ON_DEVICE))
            model.voicePartial(attempt.draft.id, "A thought")
            assertEquals("A thought", model.voice?.partial)
            assertNull(model.editor.payload())
            model.voiceResult(attempt.draft.id, raw)
            model.voiceResult(attempt.draft.id, "Late callback")
            assertNull(model.voice)
            assertEquals(raw, model.editor.original)
            assertEquals(raw, model.editor.text)
            model.changeText("Reviewed")
            assertEquals(0, server.requestCount)
            model.saveDraft()
            advanceUntilIdle()
            val sent = model.pending.single().payload
            assertEquals(raw, sent.rawText)
            assertEquals("Reviewed", sent.text)
            assertEquals(InputType.VOICE, sent.inputType)
            assertEquals(attempt.draft.id, sent.id)
        }
    }

    @Test
    fun `fake canceled denied and empty speech attempts leave typed capture available`() = runTest {
        exercise { model, server, _ ->
            val attempt = checkNotNull(model.beginVoice(SpeechEngine.SYSTEM))
            model.voiceFailed(attempt.draft.id, "Canceled")
            model.voiceResult(attempt.draft.id, "Delayed final")
            assertNull(model.editor.payload())
            val denied = checkNotNull(model.beginVoice(SpeechEngine.SYSTEM))
            model.voiceFailed(denied.draft.id, "Permission denied")
            assertEquals("Permission denied", model.voiceError)
            val empty = checkNotNull(model.beginVoice(SpeechEngine.ON_DEVICE))
            model.voicePartial(empty.draft.id, "Unfinished")
            model.voiceResult(empty.draft.id, null)
            assertTrue(model.offerSystemSpeech)
            model.changeText("Typed instead")
            assertEquals(InputType.TEXT, model.editor.payload()?.inputType)
            assertEquals(0, server.requestCount)
        }
    }

    @Test
    fun `a different token hides pending text and the original token restores it`() = runTest {
        exercise { model, server, outbox ->
            val owner = DeviceConnection(checkNotNull(model.url), token, true)
            model.changeText(raw)
            model.saveDraft()
            advanceUntilIdle()
            val pending = model.pending.single()
            outbox.publish(owner, QueueSnapshot(listOf(pending.copy(failure = QueueFailure.AUTH))))
            advanceUntilIdle()
            assertTrue(model.pending.single().error.orEmpty().contains("Access denied"))
            val url = server.url("/api/v1").toString()
            model.saveConnection(url, "y".repeat(43))
            advanceUntilIdle()
            assertTrue(model.pending.isEmpty())
            model.saveConnection(url, token)
            advanceUntilIdle()
            assertEquals(raw, model.pending.single().payload.rawText)
            model.forgetConnection()
            advanceUntilIdle()
            assertTrue(model.pending.isEmpty())
        }
    }

    @Test
    fun `inbox edit saves only display text and preserves draft after a failed request`() = runTest {
        exercise { model, server, _ ->
            server.enqueue(response(200, "[${record()}]"))
            model.refreshInbox()
            advanceUntilIdle()
            val original = checkNotNull(model.records).single()
            model.startEdit(original)
            model.changeEdit("Edited")
            server.enqueue(response(500))
            model.saveEdit(original)
            advanceUntilIdle()
            assertEquals("Edited", model.edit?.text)
            assertEquals(raw, model.records?.single()?.rawText)
            assertTrue(model.inboxError.orEmpty().contains("Try again"))

            server.enqueue(response(200, record(text = "Edited")))
            model.saveEdit(original)
            advanceUntilIdle()
            assertNull(model.edit)
            assertEquals(original.copy(text = "Edited"), model.records?.single())
            server.enqueue(response(204))
            var confirmed = false
            model.deleteRecord(original) { confirmed = true }
            advanceUntilIdle()
            assertTrue(confirmed)
            assertTrue(checkNotNull(model.records).isEmpty())

            assertEquals("GET", server.takeRequest().method)
            repeat(2) {
                val edit = server.takeRequest()
                assertEquals("PATCH", edit.method)
                assertEquals("/api/v1/captures/$id", edit.path)
                assertEquals("""{"text":"Edited"}""", edit.body.readUtf8())
            }
            val deletion = server.takeRequest()
            assertEquals("DELETE", deletion.method)
            assertEquals("/api/v1/captures/$id", deletion.path)
        }
    }

    @Test
    fun `micro sessions match the web boundary and use Istanbul time`() {
        val latest = item("00000000-0000-0000-0000-000000000002", captureTime)
        val tie = item("00000000-0000-0000-0000-000000000001", captureTime)
        val exactlyTen = item("00000000-0000-0000-0000-000000000003", captureTime.minusSeconds(600))
        val justOver = item("00000000-0000-0000-0000-000000000004", captureTime.minusSeconds(1200).minusNanos(1000))
        assertEquals(listOf(listOf(tie, latest, exactlyTen), listOf(justOver)),
            inboxSessions(listOf(justOver, exactlyTen, latest, tie)))
        assertEquals("29 Nov 2026, 14:06", displayTime(captureTime))
    }

    @Test
    fun `capture text validation preserves the contract for whitespace and Unicode`() {
        assertFalse(validText("\u0085\u00a0\u001e"))
        assertFalse(validText("text\ud800"))
        assertTrue(validText("💡".repeat(10_000)))
        assertFalse(validText("💡".repeat(10_001)))
        assertTrue(validText(" a "))
    }

    private suspend fun TestScope.exercise(
        test: suspend TestScope.(MobileWorkspace, MockWebServer, FakeOutbox) -> Unit,
    ) {
        MockWebServer().use { server ->
            val dispatcher = StandardTestDispatcher(testScheduler)
            Dispatchers.setMain(dispatcher)
            val initial = DeviceConnection(server.url("/api/v1").toString(), token, true)
            val store = object : ConnectionStore {
                private var connection: DeviceConnection? = initial
                override fun load() = connection
                override fun save(connection: DeviceConnection) { this.connection = connection }
                override fun forget() { connection = null }
            }
            val outbox = FakeOutbox()
            val model = MobileWorkspace(store, outbox, allowDebugHttp = true, io = dispatcher, beginDraft = { CaptureDraft(id, captureTime) })
            try {
                advanceUntilIdle()
                test(model, server, outbox)
            } finally {
                model.viewModelScope.cancel()
                Dispatchers.resetMain()
            }
        }
    }

    private fun response(status: Int, body: String = "") = MockResponse().setResponseCode(status).setBody(body)

    private fun record(text: String = raw) = """
        {
            "id":"$id", "raw_text":${Json.encodeToString(raw)}, "text":${Json.encodeToString(text)},
            "captured_at":"$captureTime", "received_at":"$captureTime", "source":"android",
            "input_type":"text"
        }
    """.trimIndent()

    private fun item(id: String, time: Instant): CaptureRecord =
        CaptureRecord(UUID.fromString(id), raw, raw, time, time, CaptureSource.ANDROID, InputType.TEXT)
}

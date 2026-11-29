package dev.lopix.dropi.mobile

import androidx.lifecycle.viewModelScope
import dev.lopix.dropi.core.CaptureDraft
import dev.lopix.dropi.core.CaptureRecord
import dev.lopix.dropi.core.CaptureSource
import dev.lopix.dropi.core.InputType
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
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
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
    fun `typed capture keeps its start across edits and waits for server acknowledgement`() = runTest {
        exercise(connected = false) { model, server ->
            model.changeText("A")
            assertEquals(CaptureDraft(id, captureTime), model.editor.draft)
            model.changeText(raw)
            model.saveDraft()
            advanceUntilIdle()
            assertEquals(0, server.requestCount)
            assertEquals(raw, model.pending.single().payload.rawText)
            assertTrue(model.captureStatus.orEmpty().startsWith("Pending"))
            assertEquals("", model.editor.text)

            model.saveConnection(server.url("/api/v1").toString(), token)
            advanceUntilIdle()
            server.enqueue(response(201, record()))
            model.retryPending()
            advanceUntilIdle()
            val request = server.takeRequest()
            assertEquals("Bearer $token", request.getHeader("Authorization"))
            val body = Json.parseToJsonElement(request.body.readUtf8()).jsonObject
            assertEquals(raw, body.getValue("raw_text").jsonPrimitive.content)
            assertEquals(captureTime.toString(), body.getValue("captured_at").jsonPrimitive.content)
            assertEquals(id.toString(), body.getValue("id").jsonPrimitive.content)
            assertEquals("text", body.getValue("input_type").jsonPrimitive.content)
            assertFalse(body.containsKey("text"))
            assertTrue(model.pending.isEmpty())
            assertEquals("Synced", model.captureStatus)
        }
    }

    @Test
    fun `fake recognizer callbacks show partial then preserve first final transcript through review`() = runTest {
        exercise { model, server ->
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
            server.enqueue(response(201, record(text = "Reviewed", voice = true)))
            model.saveDraft()
            advanceUntilIdle()
            val sent = Json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject
            assertEquals(raw, sent.getValue("raw_text").jsonPrimitive.content)
            assertEquals("Reviewed", sent.getValue("text").jsonPrimitive.content)
            assertEquals("voice", sent.getValue("input_type").jsonPrimitive.content)
            assertEquals(attempt.draft.id.toString(), sent.getValue("id").jsonPrimitive.content)
            assertTrue(model.pending.isEmpty())
        }
    }

    @Test
    fun `fake canceled denied and empty speech attempts leave typed capture available`() = runTest {
        exercise { model, server ->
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
    fun `network and auth errors retain the exact request and block changing its destination`() = runTest {
        exercise { model, server ->
            server.enqueue(response(200, "[${record()}]"))
            model.refreshInbox()
            advanceUntilIdle()
            assertEquals(1, model.records?.size)
            server.takeRequest()

            server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST))
            model.changeText(raw)
            model.saveDraft()
            advanceUntilIdle()
            val firstRequest = server.takeRequest().body.readUtf8()
            assertTrue(model.pending.single().error.orEmpty().contains("Could not reach"))
            val destination = model.url
            model.saveConnection("https://other.example/api/v1", token)
            advanceUntilIdle()
            assertEquals(destination, model.url)
            assertTrue(model.settingsStatus.orEmpty().contains("before changing"))

            server.enqueue(response(401, """{"detail":"unauthorized"}"""))
            model.retryPending()
            advanceUntilIdle()
            assertEquals(firstRequest, server.takeRequest().body.readUtf8())
            assertTrue(model.pending.single().error.orEmpty().contains("Access denied"))
            assertNull(model.records)

            server.enqueue(response(200, record()))
            model.retryPending()
            advanceUntilIdle()
            assertEquals(firstRequest, server.takeRequest().body.readUtf8())
            assertTrue(model.pending.isEmpty())
        }
    }

    @Test
    fun `server tombstone leaves a terminal pending item available to copy or discard`() = runTest {
        exercise { model, server ->
            server.enqueue(response(409, """{"detail":"capture_deleted"}"""))
            model.changeText(raw)
            model.saveDraft()
            advanceUntilIdle()
            assertTrue(model.pending.single().terminal)
            assertEquals(raw, model.pending.single().payload.rawText)
            model.retryPending()
            advanceUntilIdle()
            assertEquals(1, server.requestCount)
            model.discardPending(id)
            advanceUntilIdle()
            assertTrue(model.pending.isEmpty())
        }
    }

    @Test
    fun `inbox edit saves only display text and preserves draft after a failed request`() = runTest {
        exercise { model, server ->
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
        connected: Boolean = true,
        test: suspend TestScope.(MobileWorkspace, MockWebServer) -> Unit,
    ) {
        MockWebServer().use { server ->
            val dispatcher = StandardTestDispatcher(testScheduler)
            Dispatchers.setMain(dispatcher)
            val initial = if (connected) DeviceConnection(server.url("/api/v1").toString(), token, true) else null
            val store = object : ConnectionStore {
                private var connection = initial
                override fun load() = connection
                override fun save(connection: DeviceConnection) { this.connection = connection }
                override fun forget() { connection = null }
            }
            val model = MobileWorkspace(store, allowDebugHttp = true, io = dispatcher, beginDraft = { CaptureDraft(id, captureTime) })
            try {
                advanceUntilIdle()
                test(model, server)
            } finally {
                model.viewModelScope.cancel()
                Dispatchers.resetMain()
            }
        }
    }

    private fun response(status: Int, body: String = "") = MockResponse().setResponseCode(status).setBody(body)

    private fun record(text: String = raw, voice: Boolean = false) = """
        {
            "id":"$id", "raw_text":${Json.encodeToString(raw)}, "text":${Json.encodeToString(text)},
            "captured_at":"$captureTime", "received_at":"$captureTime", "source":"android",
            "input_type":"${if (voice) "voice" else "text"}"
        }
    """.trimIndent()

    private fun item(id: String, time: Instant): CaptureRecord =
        CaptureRecord(UUID.fromString(id), raw, raw, time, time, CaptureSource.ANDROID, InputType.TEXT)
}

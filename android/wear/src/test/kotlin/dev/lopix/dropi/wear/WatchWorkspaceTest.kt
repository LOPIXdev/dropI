package dev.lopix.dropi.wear

import androidx.lifecycle.viewModelScope
import dev.lopix.dropi.core.CaptureDraft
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
class WatchWorkspaceTest {
    private val captureTime = Instant.parse("2026-11-29T12:30:01.123456Z")
    private val id = UUID.fromString("d1e3dda6-af48-49aa-bdac-2a133c657bbf")
    private val original = "  Watch thought 💡\n"
    private val token = "x".repeat(43)

    @Test
    fun `fake system speech result waits for review and keeps the exact first final transcript`() = runTest {
        exercise { watch, server ->
            assertTrue(watch.startInput(InputType.VOICE))
            val input = checkNotNull(watch.activeInput)
            assertFalse(watch.startInput(InputType.TEXT))
            watch.receiveInput(InputType.VOICE, original)
            watch.receiveInput(InputType.VOICE, "Late result")
            assertEquals(original, watch.review?.raw)
            assertEquals(original, watch.review?.text)
            watch.changeReview("Corrected")
            assertEquals(0, server.requestCount)
            server.enqueue(replied(201, record(text = "Corrected", type = "voice")))
            watch.saveReview()
            advanceUntilIdle()

            val request = server.takeRequest()
            val body = Json.parseToJsonElement(request.body.readUtf8()).jsonObject
            assertEquals("POST", request.method)
            assertEquals("/api/v1/captures", request.path)
            assertEquals("Bearer $token", request.getHeader("Authorization"))
            assertEquals(input.draft.id.toString(), body.getValue("id").jsonPrimitive.content)
            assertEquals(input.draft.capturedAt.toString(), body.getValue("captured_at").jsonPrimitive.content)
            assertEquals("voice", body.getValue("input_type").jsonPrimitive.content)
            assertEquals("wear", body.getValue("source").jsonPrimitive.content)
            assertEquals(original, body.getValue("raw_text").jsonPrimitive.content)
            assertEquals("Corrected", body.getValue("text").jsonPrimitive.content)
            assertEquals(0, watch.pendingCount)
            assertEquals("Synced", watch.notice?.text)
        }
    }

    @Test
    fun `fake canceled or empty speech and unavailable providers leave text capture usable`() = runTest {
        exercise { watch, server ->
            watch.startInput(InputType.VOICE)
            watch.endInput(InputType.VOICE, "Speech canceled.")
            watch.receiveInput(InputType.VOICE, "Late result")
            assertNull(watch.review)
            assertFalse(checkNotNull(watch.notice).error)

            watch.startInput(InputType.VOICE)
            watch.receiveInput(InputType.VOICE, " \n")
            assertNull(watch.review)
            assertTrue(checkNotNull(watch.notice).error)

            watch.startInput(InputType.TEXT)
            watch.useInlineText()
            assertTrue(watch.inlineText)
            watch.receiveInput(InputType.TEXT, "Typed instead")
            assertEquals(InputType.TEXT, watch.review?.input?.type)
            assertFalse(watch.inlineText)
            watch.cancelReview()
            watch.saveReview()
            advanceUntilIdle()
            assertNull(watch.review)
            assertEquals(0, watch.pendingCount)
            assertEquals(0, server.requestCount)
        }
    }

    @Test
    fun `text saved before setup stays pending until manual retry is acknowledged`() = runTest {
        exercise(connected = false) { watch, server ->
            watch.startInput(InputType.TEXT)
            val started = watch.activeInput?.draft
            watch.receiveInput(InputType.TEXT, original)
            watch.saveReview()
            advanceUntilIdle()
            assertEquals("Pending on watch", watch.notice?.text)
            assertEquals(1, watch.pendingCount)
            assertEquals(0, server.requestCount)

            watch.saveConnection(server.url("/api/v1/").toString(), token) {}
            advanceUntilIdle()
            assertEquals(0, server.requestCount)
            server.enqueue(replied(201, record()))
            watch.retryPending()
            advanceUntilIdle()
            val body = Json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject
            assertEquals(started?.capturedAt.toString(), body.getValue("captured_at").jsonPrimitive.content)
            assertEquals(started?.id.toString(), body.getValue("id").jsonPrimitive.content)
            assertEquals("text", body.getValue("input_type").jsonPrimitive.content)
            assertEquals(original, body.getValue("raw_text").jsonPrimitive.content)
            assertFalse(body.containsKey("text"))
            assertEquals(0, watch.pendingCount)
            assertEquals("Synced", watch.notice?.text)
        }
    }

    @Test
    fun `transport and token failures leave pending payload unchanged for retry to the same API`() = runTest {
        exercise { watch, server ->
            watch.startInput(InputType.TEXT)
            watch.receiveInput(InputType.TEXT, original)
            server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST))
            watch.saveReview()
            advanceUntilIdle()
            val request = server.takeRequest().body.readUtf8()
            assertEquals(1, watch.pendingCount)
            assertEquals("Could not connect. Retry sync.", watch.notice?.text)

            server.enqueue(replied(401, """{"detail":"unauthorized"}"""))
            watch.retryPending()
            advanceUntilIdle()
            assertEquals(request, server.takeRequest().body.readUtf8())
            assertEquals(1, watch.retryableCount)
            assertEquals("Access denied. Check Connection.", watch.notice?.text)

            val destination = checkNotNull(watch.url)
            watch.saveConnection("https://other.example/api/v1", token) {}
            advanceUntilIdle()
            assertEquals(destination, watch.url)
            assertTrue(watch.connectionNotice?.error == true)
            val replacement = "y".repeat(43)
            watch.saveConnection(destination, replacement) {}
            advanceUntilIdle()

            server.enqueue(replied(200, record()))
            watch.retryPending()
            advanceUntilIdle()
            val retry = server.takeRequest()
            assertEquals("Bearer $replacement", retry.getHeader("Authorization"))
            assertEquals(request, retry.body.readUtf8())
            assertEquals(0, watch.pendingCount)
        }
    }

    @Test
    fun `terminal conflict is visible and skipped by Retry without silently removing the local copy`() = runTest {
        exercise { watch, server ->
            watch.startInput(InputType.TEXT)
            watch.receiveInput(InputType.TEXT, original)
            server.enqueue(replied(409, """{"detail":"capture_deleted"}"""))
            watch.saveReview()
            advanceUntilIdle()
            assertEquals(1, watch.pendingCount)
            assertEquals(0, watch.retryableCount)
            assertTrue(watch.notice?.error == true)
            watch.retryPending()
            advanceUntilIdle()
            assertEquals(1, server.requestCount)
            watch.discardPending()
            advanceUntilIdle()
            assertEquals(0, watch.pendingCount)
        }
    }

    @Test
    fun `mismatched server acknowledgement cannot mark a drop as synced`() = runTest {
        exercise { watch, server ->
            watch.startInput(InputType.TEXT)
            watch.receiveInput(InputType.TEXT, original)
            server.enqueue(replied(201, record(recordId = UUID.randomUUID())))
            watch.saveReview()
            advanceUntilIdle()
            assertEquals(1, watch.pendingCount)
            assertTrue(watch.notice?.error == true)
            assertEquals("Unconfirmed response. Retry sync.", watch.notice?.text)
        }
    }

    @Test
    fun `blank oversized or invalid edited text cannot be saved`() = runTest {
        exercise { watch, server ->
            watch.startInput(InputType.TEXT)
            watch.receiveInput(InputType.TEXT, original)
            watch.changeReview("\u0085\u00a0\n")
            watch.saveReview()
            advanceUntilIdle()
            assertEquals(original, watch.review?.raw)
            assertEquals(0, server.requestCount)
            assertFalse(validWatchText("broken\ud800"))
            assertTrue(validWatchText("💡".repeat(10_000)))
            assertFalse(validWatchText("💡".repeat(10_001)))
        }
    }

    @Test
    fun `closing setup clears in-memory form values and keeps the saved connection`() = runTest {
        exercise { watch, _ ->
            val savedUrl = watch.url
            watch.openConnection()
            assertEquals(savedUrl, watch.connectionAddress)
            watch.changeConnectionAddress("https://test.example/api/v1")
            watch.changeConnectionToken(token)
            assertEquals(token, watch.connectionToken)
            watch.closeConnection()
            assertEquals("", watch.connectionToken)
            assertEquals("", watch.connectionAddress)
            assertEquals(savedUrl, watch.url)
        }
    }

    private suspend fun TestScope.exercise(
        connected: Boolean = true,
        test: suspend TestScope.(WatchWorkspace, MockWebServer) -> Unit,
    ) {
        MockWebServer().use { server ->
            val dispatcher = StandardTestDispatcher(testScheduler)
            Dispatchers.setMain(dispatcher)
            val initial = if (connected) WatchConnection(server.url("/api/v1").toString(), token, true) else null
            val store = object : WatchConnectionStore {
                private var connection = initial
                override fun load() = connection
                override fun save(connection: WatchConnection) { this.connection = connection }
                override fun forget() { connection = null }
            }
            val watch = WatchWorkspace(store, allowDebugHttp = true, io = dispatcher, beginDraft = { CaptureDraft(id, captureTime) })
            try {
                advanceUntilIdle()
                test(watch, server)
            } finally {
                watch.viewModelScope.cancel()
                Dispatchers.resetMain()
            }
        }
    }

    private fun replied(status: Int, body: String) = MockResponse().setResponseCode(status).setBody(body)

    private fun record(text: String = original, type: String = "text", recordId: UUID = id) = """
        {"id":"$recordId","raw_text":${Json.encodeToString(original)},"text":${Json.encodeToString(text)},
         "captured_at":"$captureTime","received_at":"$captureTime","source":"wear","input_type":"$type"}
    """.trimIndent()
}

package dev.lopix.dropi.core

import java.util.UUID

interface CaptureQueue {
    /** Durably retain the original payload. A repeated ID must never replace its payload. */
    suspend fun enqueue(capture: CaptureCreate)

    suspend fun pending(): List<CaptureCreate>

    /** Remove a payload after the API has acknowledged that capture. */
    suspend fun acknowledge(id: UUID)
}

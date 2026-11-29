package dev.lopix.dropi.nativecapture

import android.content.Context
import android.content.pm.ApplicationInfo
import android.database.sqlite.SQLiteException
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dev.lopix.dropi.core.CaptureCreate
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class NativeRuntime private constructor(private val context: Context) : Outbox {
    val connections: ConnectionStore = KeystoreConnectionStore(
        context, "dropi.${context.packageName.substringAfterLast('.')}.connection",
        context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0,
    )
    private val queue = SqliteQueue(context)
    private val draining = Mutex()

    override fun observe(connection: DeviceConnection) = queue.revision
        .map { queue.snapshot(connection.scope) }.flowOn(Dispatchers.IO)

    override suspend fun enqueue(connection: DeviceConnection, capture: CaptureCreate) = withContext(Dispatchers.IO) {
        queue.enqueue(connection.scope, capture)
        // A successor covers a write that lands after an active worker's final read.
        schedule(ExistingWorkPolicy.APPEND_OR_REPLACE)
    }

    override suspend fun retry(connection: DeviceConnection) = withContext(Dispatchers.IO) {
        queue.clearAuth(connection.scope)
        schedule(ExistingWorkPolicy.APPEND_OR_REPLACE)
    }

    override suspend fun discard(connection: DeviceConnection, ids: List<UUID>) = withContext(Dispatchers.IO) {
        draining.withLock { queue.discard(connection.scope, ids) }
    }

    suspend fun resume() = withContext(Dispatchers.IO) {
        val connection = runCatching { connections.load() }.getOrNull() ?: return@withContext
        val entries = try {
            queue.snapshot(connection.scope).pending
        } catch (_: SQLiteException) {
            return@withContext
        }
        if (entries.any { !it.terminal } && entries.none { it.failure == QueueFailure.AUTH }) {
            schedule(ExistingWorkPolicy.KEEP)
        }
    }

    private fun schedule(policy: ExistingWorkPolicy) {
        val request = OneTimeWorkRequestBuilder<DropSyncWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        // The queue is already committed. If scheduling is unavailable, resume checks it again.
        try {
            WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, policy, request)
        } catch (_: IllegalStateException) {
            return
        }
    }

    internal suspend fun drain(): Boolean = withContext(Dispatchers.IO) {
        draining.withLock {
            val connection = runCatching { connections.load() }.getOrNull() ?: return@withLock false
            val api = connection.client()
            drainQueue(queue, connection.scope, stillActive = {
                ensureActive()
                runCatching { connections.load()?.scope }.getOrNull() == connection.scope
            }, create = { payload ->
                api.create(payload)
            })
        }
    }

    companion object {
        private const val WORK_NAME = "dropi-outbox"
        private var instance: NativeRuntime? = null

        @Synchronized
        fun get(context: Context): NativeRuntime = instance ?: NativeRuntime(context.applicationContext).also { instance = it }
    }
}

class DropSyncWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result = try {
        if (NativeRuntime.get(applicationContext).drain()) Result.retry() else Result.success()
    } catch (_: SQLiteException) {
        Result.retry()
    }
}

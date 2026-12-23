package com.example.network

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

data class LoadTestConfig(
    val targetUrl: String,
    val concurrency: Int = 50,
    val totalRequests: Int = 10000,
    val timeoutMs: Int = 5000,
)

data class LoadTestStats(
    val sentCount: Int = 0,
    val successCount: Int = 0,
    val failedCount: Int = 0,
    val rps: Double = 0.0,
    val avgLatencyMs: Double = 0.0,
    val elapsedSeconds: Long = 0L,
    val isComplete: Boolean = false,
)

object LoadTestEngine {

    suspend fun run(
        config: LoadTestConfig,
        onUpdate: (LoadTestStats) -> Unit,
    ) = withContext(Dispatchers.IO) {
        val successful = AtomicInteger(0)
        val failed = AtomicInteger(0)
        val totalLatencyMs = AtomicLong(0L)
        val latencyCount = AtomicInteger(0)
        val startTimeMs = System.currentTimeMillis()
        val semaphore = Semaphore(config.concurrency)

        fun snapshot(isComplete: Boolean): LoadTestStats {
            val ok = successful.get()
            val fail = failed.get()
            val sent = ok + fail
            val elapsedMs = (System.currentTimeMillis() - startTimeMs).coerceAtLeast(1L)
            val elapsedSec = elapsedMs / 1000L
            val rps = sent * 1000.0 / elapsedMs.toDouble()
            val latCount = latencyCount.get()
            val avgLat = if (latCount > 0) totalLatencyMs.get().toDouble() / latCount else 0.0
            return LoadTestStats(
                sentCount = sent,
                successCount = ok,
                failedCount = fail,
                rps = rps,
                avgLatencyMs = avgLat,
                elapsedSeconds = elapsedSec,
                isComplete = isComplete,
            )
        }

        onUpdate(snapshot(isComplete = false))

        coroutineScope {
            val monitorJob = launch {
                while (isActive) {
                    delay(250L)
                    onUpdate(snapshot(isComplete = false))
                }
            }

            val workerJobs = List(config.totalRequests) {
                launch {
                    semaphore.withPermit {
                        if (!isActive) return@withPermit
                        val reqStart = System.currentTimeMillis()
                        var conn: HttpURLConnection? = null
                        try {
                            val url = URL(config.targetUrl)
                            conn = (url.openConnection() as HttpURLConnection).apply {
                                requestMethod = "GET"
                                connectTimeout = config.timeoutMs
                                readTimeout = config.timeoutMs
                                instanceFollowRedirects = true
                            }
                            val code = conn.responseCode
                            // Drain stream to complete request lifecycle
                            val stream = if (code in 200..399) conn.inputStream else conn.errorStream
                            stream?.use { it.readBytes() }

                            if (code == 200) {
                                successful.incrementAndGet()
                            } else {
                                failed.incrementAndGet()
                            }
                            totalLatencyMs.addAndGet(System.currentTimeMillis() - reqStart)
                            latencyCount.incrementAndGet()
                        } catch (_: Exception) {
                            failed.incrementAndGet()
                        } finally {
                            conn?.disconnect()
                        }
                    }
                }
            }

            workerJobs.forEach { it.join() }
            monitorJob.cancel()
        }

        onUpdate(snapshot(isComplete = true))
    }
}

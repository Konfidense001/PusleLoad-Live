package com.example.network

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
import java.util.Collections
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

data class LoadTestConfig(
    val targetUrl: String,
    val concurrency: Int = 50,
    val totalRequests: Int = 10000,
    val timeoutMs: Int = 5000,
    val method: String = "GET",
)

data class LoadTestStats(
    val sentCount: Int = 0,
    val successCount: Int = 0,
    val failedCount: Int = 0,
    val status2xx: Int = 0,
    val status4xx: Int = 0,
    val status5xx: Int = 0,
    val networkErrors: Int = 0,
    val rps: Double = 0.0,
    val avgLatencyMs: Double = 0.0,
    val p95LatencyMs: Double = 0.0,
    val p99LatencyMs: Double = 0.0,
    val elapsedSeconds: Long = 0L,
    val isComplete: Boolean = false,
)

object LoadTestEngine {

    suspend fun run(
        config: LoadTestConfig,
        onUpdate: (LoadTestStats) -> Unit,
    ) = withContext(Dispatchers.IO) {
        val status2xx = AtomicInteger(0)
        val status4xx = AtomicInteger(0)
        val status5xx = AtomicInteger(0)
        val otherStatus = AtomicInteger(0)
        val networkErrors = AtomicInteger(0)
        val totalLatencyMs = AtomicLong(0L)
        val latencies = Collections.synchronizedList(ArrayList<Long>(config.totalRequests.coerceAtMost(25000)))
        val startTimeMs = System.currentTimeMillis()
        val semaphore = Semaphore(config.concurrency.coerceAtLeast(1))

        fun percentile(sorted: List<Long>, p: Double): Double {
            if (sorted.isEmpty()) return 0.0
            val idx = ((p / 100.0) * (sorted.size - 1)).toInt().coerceIn(0, sorted.size - 1)
            return sorted[idx].toDouble()
        }

        fun snapshot(isComplete: Boolean): LoadTestStats {
            val s2 = status2xx.get()
            val s4 = status4xx.get()
            val s5 = status5xx.get()
            val sOther = otherStatus.get()
            val netErr = networkErrors.get()
            val ok = s2
            val fail = s4 + s5 + sOther + netErr
            val sent = ok + fail
            val elapsedMs = (System.currentTimeMillis() - startTimeMs).coerceAtLeast(1L)
            val elapsedSec = elapsedMs / 1000L
            val rps = sent * 1000.0 / elapsedMs.toDouble()

            val sortedLatencies = synchronized(latencies) {
                if (latencies.isEmpty()) emptyList() else latencies.sorted()
            }
            val avgLat = if (sortedLatencies.isNotEmpty()) {
                totalLatencyMs.get().toDouble() / sortedLatencies.size
            } else {
                0.0
            }

            return LoadTestStats(
                sentCount = sent,
                successCount = ok,
                failedCount = fail,
                status2xx = s2,
                status4xx = s4,
                status5xx = s5,
                networkErrors = netErr,
                rps = rps,
                avgLatencyMs = avgLat,
                p95LatencyMs = percentile(sortedLatencies, 95.0),
                p99LatencyMs = percentile(sortedLatencies, 99.0),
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

            val workerJobs = List(config.totalRequests.coerceAtLeast(1)) {
                launch {
                    semaphore.withPermit {
                        if (!isActive) return@withPermit
                        val reqStart = System.currentTimeMillis()
                        var conn: HttpURLConnection? = null
                        try {
                            val url = URL(config.targetUrl)
                            conn = (url.openConnection() as HttpURLConnection).apply {
                                requestMethod = config.method
                                connectTimeout = config.timeoutMs
                                readTimeout = config.timeoutMs
                                instanceFollowRedirects = true
                                if (config.method == "POST") {
                                    doOutput = true
                                    outputStream.use { it.write(ByteArray(0)) }
                                }
                            }
                            val code = conn.responseCode
                            val stream = if (code in 200..399) conn.inputStream else conn.errorStream
                            stream?.use { it.readBytes() }

                            when (code) {
                                in 200..299 -> status2xx.incrementAndGet()
                                in 400..499 -> status4xx.incrementAndGet()
                                in 500..599 -> status5xx.incrementAndGet()
                                else -> otherStatus.incrementAndGet()
                            }
                            val lat = System.currentTimeMillis() - reqStart
                            totalLatencyMs.addAndGet(lat)
                            latencies.add(lat)
                        } catch (_: Exception) {
                            networkErrors.incrementAndGet()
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

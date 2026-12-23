package com.example.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.Collections
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

data class LoadTestConfig(
    val targetUrl: String,
    val concurrency: Int = 50,
    val totalRequests: Int = 10000,
    val timeoutMs: Int = 5000,
    val method: String = "GET",
    val customHeaders: String = "",
    val jsonBody: String = "",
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

    private fun parseHeaders(raw: String): List<Pair<String, String>> {
        if (raw.isBlank()) return emptyList()
        return raw.lineSequence()
            .map { it.trim() }
            .filter { it.contains(":") }
            .mapNotNull { line ->
                val idx = line.indexOf(':')
                val k = line.substring(0, idx).trim()
                val v = line.substring(idx + 1).trim()
                if (k.isNotEmpty()) k to v else null
            }
            .toList()
    }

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

        val dispatcher = Dispatcher().apply {
            maxRequests = config.concurrency.coerceAtLeast(64)
            maxRequestsPerHost = config.concurrency.coerceAtLeast(64)
        }
        val client = OkHttpClient.Builder()
            .dispatcher(dispatcher)
            .connectionPool(ConnectionPool(config.concurrency.coerceAtLeast(10), 5, TimeUnit.MINUTES))
            .connectTimeout(config.timeoutMs.toLong(), TimeUnit.MILLISECONDS)
            .readTimeout(config.timeoutMs.toLong(), TimeUnit.MILLISECONDS)
            .writeTimeout(config.timeoutMs.toLong(), TimeUnit.MILLISECONDS)
            .followRedirects(true)
            .build()

        val parsedHeaders = parseHeaders(config.customHeaders)
        val jsonMediaType = "application/json; charset=utf-8".toMediaType()

        fun buildRequest(): Request {
            val builder = Request.Builder().url(config.targetUrl)
            parsedHeaders.forEach { (k, v) -> builder.addHeader(k, v) }
            when (config.method) {
                "POST" -> {
                    val body = config.jsonBody.ifBlank { "{}" }.toRequestBody(jsonMediaType)
                    builder.post(body)
                }
                "HEAD" -> builder.head()
                else -> builder.get()
            }
            return builder.build()
        }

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

        try {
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
                            try {
                                client.newCall(buildRequest()).execute().use { response ->
                                    response.body?.bytes()
                                    when (response.code) {
                                        in 200..299 -> status2xx.incrementAndGet()
                                        in 400..499 -> status4xx.incrementAndGet()
                                        in 500..599 -> status5xx.incrementAndGet()
                                        else -> otherStatus.incrementAndGet()
                                    }
                                    val lat = System.currentTimeMillis() - reqStart
                                    totalLatencyMs.addAndGet(lat)
                                    latencies.add(lat)
                                }
                            } catch (_: Exception) {
                                networkErrors.incrementAndGet()
                            }
                        }
                    }
                }

                workerJobs.forEach { it.join() }
                monitorJob.cancel()
            }
        } finally {
            client.dispatcher.executorService.shutdown()
            client.connectionPool.evictAll()
        }

        onUpdate(snapshot(isComplete = true))
    }
}

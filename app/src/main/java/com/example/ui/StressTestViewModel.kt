package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.model.RunHistoryItem
import com.example.model.StressTestPhase
import com.example.model.StressTestUiState
import com.example.model.UrlValidationError
import com.example.model.UrlValidator
import com.example.network.LoadTestConfig
import com.example.network.LoadTestEngine
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class StressTestViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(StressTestUiState())
    val uiState: StateFlow<StressTestUiState> = _uiState.asStateFlow()

    private var sequenceJob: Job? = null

    fun onUrlInputChange(newValue: String) {
        _uiState.update { state ->
            state.copy(
                urlInput = newValue,
                validationError = null,
            )
        }
    }

    fun onSelectRecentLink(link: String) {
        _uiState.update { state ->
            state.copy(
                urlInput = link,
                validationError = null,
            )
        }
    }

    fun clearUrlInput() {
        _uiState.update { state ->
            state.copy(
                urlInput = "",
                validationError = null,
            )
        }
    }

    fun onConcurrencyChange(concurrency: Int) {
        _uiState.update { it.copy(concurrency = concurrency) }
    }

    fun onTotalRequestsChange(totalRequests: Int) {
        _uiState.update { it.copy(totalRequests = totalRequests) }
    }

    fun onHttpMethodChange(method: String) {
        _uiState.update { it.copy(httpMethod = method) }
    }

    fun onCustomHeadersChange(headers: String) {
        _uiState.update { it.copy(customHeaders = headers) }
    }

    fun onJsonBodyChange(body: String) {
        _uiState.update { it.copy(jsonBody = body) }
    }

    fun onRunModeChange(mode: String) {
        _uiState.update { it.copy(runMode = mode, dispatchStatus = null) }
    }

    fun onGithubRepoChange(repo: String) {
        _uiState.update { it.copy(githubRepo = repo) }
    }

    fun onGithubWorkflowChange(workflow: String) {
        _uiState.update { it.copy(githubWorkflow = workflow) }
    }

    fun onGithubTokenChange(token: String) {
        _uiState.update { it.copy(githubToken = token) }
    }

    fun startStressTest() {
        val raw = _uiState.value.urlInput
        if (raw.isBlank()) {
            _uiState.update { it.copy(validationError = UrlValidationError.EMPTY) }
            return
        }

        val parsed = UrlValidator.parse(raw)
        if (parsed == null) {
            _uiState.update { it.copy(validationError = UrlValidationError.INVALID) }
            return
        }

        sequenceJob?.cancel()
        _uiState.update { state ->
            val updatedRecent = buildList {
                add(parsed.host)
                addAll(state.recentLinks.filterNot { it.equals(parsed.host, ignoreCase = true) })
            }.take(3)

            state.copy(
                urlInput = parsed.host,
                activeTargetUrl = parsed.normalizedUrl,
                displayHost = parsed.host,
                validationError = null,
                phase = StressTestPhase.Activating(progress = 0f, stageIndex = 0),
                recentLinks = updatedRecent,
            )
        }

        sequenceJob = viewModelScope.launch {
            // Smooth 3.2-second choreographed activation animation
            val totalDurationMs = 3200L
            val frameStepMs = 32L
            val totalSteps = (totalDurationMs / frameStepMs).toInt()

            for (step in 1..totalSteps) {
                delay(frameStepMs)
                val linear = step.toFloat() / totalSteps.toFloat()
                // Ease-in-out cubic curve for tactile liquid acceleration
                val eased = if (linear < 0.5f) {
                    4f * linear * linear * linear
                } else {
                    1f - ((-2f * linear + 2f).let { it * it * it }) / 2f
                }
                val stageIndex = when {
                    linear < 0.25f -> 0
                    linear < 0.55f -> 1
                    linear < 0.85f -> 2
                    else -> 3
                }
                _uiState.update { state ->
                    state.copy(
                        phase = StressTestPhase.Activating(
                            progress = eased.coerceIn(0f, 1f),
                            stageIndex = stageIndex,
                        ),
                    )
                }
            }

            // Brief crisp lock-in beat at 100%
            _uiState.update { state ->
                state.copy(phase = StressTestPhase.Activating(progress = 1f, stageIndex = 3))
            }
            delay(260L)

            // Transition to real HTTP load test execution
            var pulseCycles = 1
            _uiState.update { state ->
                state.copy(
                    phase = StressTestPhase.Activated(
                        elapsedSeconds = 0L,
                        pulseCycles = pulseCycles,
                    ),
                )
            }

            val currentConfig = _uiState.value
            if (currentConfig.runMode == "GITHUB_ACTIONS") {
                val dispatchResult = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    try {
                        val client = okhttp3.OkHttpClient()
                        val mediaType = okhttp3.MediaType.Companion.run { "application/json; charset=utf-8".toMediaType() }
                        val body = okhttp3.RequestBody.Companion.run { """{"ref":"main"}""".toRequestBody(mediaType) }
                        val req = okhttp3.Request.Builder()
                            .url("https://api.github.com/repos/${currentConfig.githubRepo.trim()}/actions/workflows/${currentConfig.githubWorkflow.trim()}/dispatches")
                            .addHeader("Accept", "application/vnd.github+json")
                            .addHeader("Authorization", "Bearer ${currentConfig.githubToken.trim()}")
                            .addHeader("X-GitHub-Api-Version", "2022-11-28")
                            .post(body)
                            .build()
                        client.newCall(req).execute().use { resp ->
                            if (resp.isSuccessful) {
                                "Dispatched to GitHub Actions (HTTP ${resp.code})"
                            } else {
                                "Dispatch failed: HTTP ${resp.code} ${resp.message}"
                            }
                        }
                    } catch (e: Exception) {
                        "Dispatch error: ${e.message ?: "Unknown error"}"
                    }
                }
                _uiState.update { state ->
                    state.copy(
                        dispatchStatus = dispatchResult,
                        phase = StressTestPhase.Activated(
                            elapsedSeconds = 0L,
                            pulseCycles = 1,
                            totalRequests = 1,
                            sentCount = 1,
                            successCount = if (dispatchResult.startsWith("Dispatched")) 1 else 0,
                            failedCount = if (dispatchResult.startsWith("Dispatched")) 0 else 1,
                            isComplete = true,
                        ),
                    )
                }
                return@launch
            }

            LoadTestEngine.run(
                config = LoadTestConfig(
                    targetUrl = parsed.normalizedUrl,
                    concurrency = currentConfig.concurrency,
                    totalRequests = currentConfig.totalRequests,
                    method = currentConfig.httpMethod,
                    customHeaders = currentConfig.customHeaders,
                    jsonBody = currentConfig.jsonBody,
                ),
                onUpdate = { stats ->
                    pulseCycles += 1
                    _uiState.update { state ->
                        val updatedHistory = if (stats.isComplete) {
                            (listOf(
                                RunHistoryItem(
                                    host = parsed.host,
                                    method = currentConfig.httpMethod,
                                    sent = stats.sentCount,
                                    success = stats.successCount,
                                    failed = stats.failedCount,
                                    rps = stats.rps,
                                    p95Ms = stats.p95LatencyMs,
                                    elapsedSeconds = stats.elapsedSeconds,
                                ),
                            ) + state.recentRuns).take(5)
                        } else {
                            state.recentRuns
                        }
                        state.copy(
                            recentRuns = updatedHistory,
                            phase = StressTestPhase.Activated(
                                elapsedSeconds = stats.elapsedSeconds,
                                pulseCycles = pulseCycles,
                                totalRequests = currentConfig.totalRequests,
                                sentCount = stats.sentCount,
                                successCount = stats.successCount,
                                failedCount = stats.failedCount,
                                status2xx = stats.status2xx,
                                status4xx = stats.status4xx,
                                status5xx = stats.status5xx,
                                networkErrors = stats.networkErrors,
                                rps = stats.rps,
                                avgLatencyMs = stats.avgLatencyMs,
                                p95LatencyMs = stats.p95LatencyMs,
                                p99LatencyMs = stats.p99LatencyMs,
                                isComplete = stats.isComplete,
                            ),
                        )
                    }
                },
            )
        }
    }

    fun stopAndReset() {
        sequenceJob?.cancel()
        sequenceJob = null
        _uiState.update { state ->
            state.copy(phase = StressTestPhase.Idle)
        }
    }

    override fun onCleared() {
        sequenceJob?.cancel()
        super.onCleared()
    }
}

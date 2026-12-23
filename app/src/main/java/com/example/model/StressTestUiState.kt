package com.example.model

import androidx.annotation.StringRes
import com.example.R

sealed interface StressTestPhase {
    data object Idle : StressTestPhase
    data class Activating(
        val progress: Float,
        val stageIndex: Int,
    ) : StressTestPhase
    data class Activated(
        val elapsedSeconds: Long,
        val pulseCycles: Int,
        val totalRequests: Int = 10000,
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
        val isComplete: Boolean = false,
    ) : StressTestPhase
}

data class RunHistoryItem(
    val host: String,
    val method: String,
    val sent: Int,
    val success: Int,
    val failed: Int,
    val rps: Double,
    val p95Ms: Double,
    val elapsedSeconds: Long,
)

enum class UrlValidationError(@param:StringRes val messageRes: Int) {
    EMPTY(R.string.url_error_empty),
    INVALID(R.string.url_error_invalid),
}

data class StressTestUiState(
    val urlInput: String = "",
    val activeTargetUrl: String = "",
    val displayHost: String = "",
    val validationError: UrlValidationError? = null,
    val phase: StressTestPhase = StressTestPhase.Idle,
    val recentLinks: List<String> = emptyList(),
    val recentRuns: List<RunHistoryItem> = emptyList(),
    val concurrency: Int = 50,
    val totalRequests: Int = 10000,
    val httpMethod: String = "GET",
    val customHeaders: String = "",
    val jsonBody: String = "",
    val runMode: String = "ON_DEVICE",
    val githubRepo: String = "Konfidense001/Loadtest",
    val githubWorkflow: String = "stress.yml",
    val githubToken: String = "",
    val dispatchStatus: String? = null,
)

object ActivationStages {
    val labelResIds: List<Int> = listOf(
        R.string.stage_parse,
        R.string.stage_calibrate,
        R.string.stage_core,
        R.string.stage_lock,
    )
}

object UrlValidator {
    private val hostRegex = Regex(
        pattern = "^(localhost|([a-zA-Z0-9]([a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?\\.)+[a-zA-Z]{2,}|\\d{1,3}(\\.\\d{1,3}){3})(:\\d{1,5})?(/.*)?$"
    )

    data class ParsedTarget(
        val normalizedUrl: String,
        val host: String,
    )

    fun parse(rawInput: String): ParsedTarget? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() }) return null

        val lower = trimmed.lowercase()
        val hasScheme = lower.startsWith("https://") || lower.startsWith("http://")
        val withoutScheme = when {
            lower.startsWith("https://") -> trimmed.substring(8)
            lower.startsWith("http://") -> trimmed.substring(7)
            lower.contains("://") -> return null
            else -> trimmed
        }

        if (withoutScheme.isEmpty() || !hostRegex.matches(withoutScheme)) {
            return null
        }

        val scheme = if (hasScheme) {
            if (lower.startsWith("http://")) "http://" else "https://"
        } else {
            "https://"
        }

        val hostOnly = withoutScheme.substringBefore('/').substringBefore('?').substringBefore('#')
        val normalized = "$scheme$withoutScheme"
        return ParsedTarget(normalizedUrl = normalized, host = hostOnly)
    }
}

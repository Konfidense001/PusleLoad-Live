package com.example.ui

import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.model.ActivationStages
import com.example.model.StressTestPhase
import com.example.model.StressTestUiState
import com.example.ui.components.BrandOrbMark
import com.example.ui.components.GlassStatusPill
import com.example.ui.components.LiquidGlassBackground
import com.example.ui.components.LiquidGlassButton
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.OrbitalPulseVisual
import com.example.ui.components.PulseWaveformCard
import com.example.ui.theme.BioMint
import com.example.ui.theme.CoralRose
import com.example.ui.theme.CrystalIndigo
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GlassBorderHighlight
import com.example.ui.theme.GlassBorderMid
import com.example.ui.theme.IceWhite
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MistText
import com.example.ui.theme.PrismAqua
import com.example.ui.theme.SkyGlow
import com.example.ui.theme.SubtleSlateText
import kotlinx.coroutines.launch

@Composable
fun StressTestScreen(
    viewModel: StressTestViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val haptics = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val emptyClipboardMessage = stringResource(id = R.string.clipboard_empty)

    BackHandler(enabled = uiState.phase !is StressTestPhase.Idle) {
        viewModel.stopAndReset()
    }

    val backdropAccent by animateColorAsState(
        targetValue = when (uiState.phase) {
            is StressTestPhase.Idle -> ElectricCyan
            is StressTestPhase.Activating -> SkyGlow
            is StressTestPhase.Activated -> BioMint
        },
        animationSpec = tween(durationMillis = 700),
        label = "backdrop_accent",
    )

    val onStartClicked: () -> Unit = {
        focusManager.clearFocus()
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        viewModel.startStressTest()
    }

    val onPasteClicked: () -> Unit = {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val pasted = clipboard?.primaryClip?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)
            ?.coerceToText(context)
            ?.toString()
            ?.trim()
        if (!pasted.isNullOrEmpty()) {
            viewModel.onUrlInputChange(pasted)
        } else {
            coroutineScope.launch {
                snackbarHostState.showSnackbar(emptyClipboardMessage)
            }
        }
    }

    LiquidGlassBackground(accentColor = backdropAccent) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                TopLiquidHeader(phase = uiState.phase)

                Spacer(modifier = Modifier.height(16.dp))

                AnimatedContent(
                    targetState = uiState.phase::class,
                    transitionSpec = {
                        (fadeIn(animationSpec = tween(360)) +
                            scaleIn(
                                initialScale = 0.94f,
                                animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow),
                            ))
                            .togetherWith(
                                fadeOut(animationSpec = tween(220)) +
                                    scaleOut(targetScale = 1.03f, animationSpec = tween(220)),
                            )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = "phase_content_transition",
                ) { phaseClass ->
                    when (phaseClass) {
                        StressTestPhase.Idle::class -> IdleView(
                            uiState = uiState,
                            onUrlChange = viewModel::onUrlInputChange,
                            onSelectRecent = viewModel::onSelectRecentLink,
                            onPasteClick = onPasteClicked,
                            onClearClick = viewModel::clearUrlInput,
                            onConcurrencyChange = viewModel::onConcurrencyChange,
                            onTotalRequestsChange = viewModel::onTotalRequestsChange,
                            onHttpMethodChange = viewModel::onHttpMethodChange,
                            onCustomHeadersChange = viewModel::onCustomHeadersChange,
                            onJsonBodyChange = viewModel::onJsonBodyChange,
                            onRunModeChange = viewModel::onRunModeChange,
                            onGithubRepoChange = viewModel::onGithubRepoChange,
                            onGithubWorkflowChange = viewModel::onGithubWorkflowChange,
                            onGithubTokenChange = viewModel::onGithubTokenChange,
                            onStartClick = onStartClicked,
                        )
                        StressTestPhase.Activating::class -> ActivatingView(
                            uiState = uiState,
                            onCancelClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.stopAndReset()
                            },
                        )
                        else -> ActivatedView(
                            uiState = uiState,
                            onStopClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.stopAndReset()
                            },
                            onExportJson = { json ->
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("PusleLoad Report", json))
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("Report JSON copied to clipboard")
                                }
                            },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 20.dp, vertical = 16.dp),
            )
        }
    }
}

@Composable
private fun TopLiquidHeader(phase: StressTestPhase) {
    val statusLabel = when (phase) {
        is StressTestPhase.Idle -> stringResource(id = R.string.badge_ready)
        is StressTestPhase.Activating -> stringResource(id = R.string.badge_activating)
        is StressTestPhase.Activated -> stringResource(id = R.string.badge_active)
    }
    val statusColor = when (phase) {
        is StressTestPhase.Idle -> ElectricCyan
        is StressTestPhase.Activating -> SkyGlow
        is StressTestPhase.Activated -> BioMint
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BrandOrbMark(
                size = 30.dp,
                active = phase is StressTestPhase.Activated,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = stringResource(id = R.string.brand_title),
                style = MaterialTheme.typography.titleLarge,
                color = IceWhite,
            )
        }

        GlassStatusPill(
            label = statusLabel,
            dotColor = statusColor,
            pulseDot = phase !is StressTestPhase.Idle,
        )
    }
}

@Composable
private fun IdleView(
    uiState: StressTestUiState,
    onUrlChange: (String) -> Unit,
    onSelectRecent: (String) -> Unit,
    onPasteClick: () -> Unit,
    onClearClick: () -> Unit,
    onConcurrencyChange: (Int) -> Unit,
    onTotalRequestsChange: (Int) -> Unit,
    onHttpMethodChange: (String) -> Unit,
    onCustomHeadersChange: (String) -> Unit,
    onJsonBodyChange: (String) -> Unit,
    onRunModeChange: (String) -> Unit,
    onGithubRepoChange: (String) -> Unit,
    onGithubWorkflowChange: (String) -> Unit,
    onGithubTokenChange: (String) -> Unit,
    onStartClick: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        OrbitalPulseVisual(
            phase = StressTestPhase.Idle,
            size = 208.dp,
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = stringResource(id = R.string.hero_title_idle),
            style = MaterialTheme.typography.displaySmall,
            color = IceWhite,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = stringResource(id = R.string.hero_subtitle_idle),
            style = MaterialTheme.typography.bodyLarge,
            color = MistText,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp),
        )

        Spacer(modifier = Modifier.height(26.dp))

        // Main 3D liquid glass link input card
        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 28.dp,
            strong = true,
            accentRim = if (uiState.validationError != null) CoralRose else ElectricCyan,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 20.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = stringResource(id = R.string.cd_url_icon),
                            tint = PrismAqua,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(id = R.string.url_input_label),
                            style = MaterialTheme.typography.titleMedium,
                            color = IceWhite,
                        )
                    }

                    TextButton(
                        onClick = onPasteClick,
                        modifier = Modifier.testTag("paste_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentPaste,
                            contentDescription = stringResource(id = R.string.cd_paste_link),
                            tint = PrismAqua,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(id = R.string.action_paste),
                            style = MaterialTheme.typography.labelMedium,
                            color = PrismAqua,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                OutlinedTextField(
                    value = uiState.urlInput,
                    onValueChange = onUrlChange,
                    placeholder = {
                        Text(
                            text = stringResource(id = R.string.url_input_placeholder),
                            style = MaterialTheme.typography.bodyLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = SubtleSlateText,
                        )
                    },
                    prefix = {
                        if (!uiState.urlInput.startsWith("http://", ignoreCase = true) &&
                            !uiState.urlInput.startsWith("https://", ignoreCase = true)
                        ) {
                            Text(
                                text = stringResource(id = R.string.url_protocol_prefix),
                                style = MaterialTheme.typography.bodyLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = PrismAqua.copy(alpha = 0.78f),
                            )
                        }
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = if (uiState.validationError != null) CoralRose else PrismAqua,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                    trailingIcon = {
                        if (uiState.urlInput.isNotEmpty()) {
                            IconButton(
                                onClick = onClearClick,
                                modifier = Modifier.testTag("clear_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(id = R.string.cd_clear_link),
                                    tint = MistText,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    },
                    singleLine = true,
                    isError = uiState.validationError != null,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        color = IceWhite,
                    ),
                    shape = RoundedCornerShape(18.dp),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Go,
                    ),
                    keyboardActions = KeyboardActions(
                        onGo = { onStartClick() },
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricCyan,
                        unfocusedBorderColor = GlassBorderHighlight.copy(alpha = 0.35f),
                        errorBorderColor = CoralRose,
                        focusedContainerColor = Color.Black.copy(alpha = 0.24f),
                        unfocusedContainerColor = Color.Black.copy(alpha = 0.18f),
                        errorContainerColor = CoralRose.copy(alpha = 0.08f),
                        cursorColor = PrismAqua,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("url_input"),
                )

                AnimatedVisibility(visible = uiState.validationError != null) {
                    uiState.validationError?.let { err ->
                        Text(
                            text = stringResource(id = err.messageRes),
                            style = MaterialTheme.typography.bodyMedium,
                            color = CoralRose,
                            modifier = Modifier.padding(top = 8.dp, start = 4.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                LoadConfigRow(
                    label = "Mode",
                    options = listOf("On-Device" to "ON_DEVICE", "GitHub Actions" to "GITHUB_ACTIONS"),
                    selected = uiState.runMode,
                    onSelect = onRunModeChange,
                )
                Spacer(modifier = Modifier.height(8.dp))

                if (uiState.runMode == "GITHUB_ACTIONS") {
                    OutlinedTextField(
                        value = uiState.githubRepo,
                        onValueChange = onGithubRepoChange,
                        label = { Text("GitHub Repo (owner/repo)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = uiState.githubWorkflow,
                        onValueChange = onGithubWorkflowChange,
                        label = { Text("Workflow file") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = uiState.githubToken,
                        onValueChange = onGithubTokenChange,
                        label = { Text("GitHub PAT (actions:write)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    LoadConfigRow(
                        label = "Concurrency",
                        options = listOf("10" to 10, "50" to 50, "100" to 100, "200" to 200),
                        selected = uiState.concurrency,
                        onSelect = onConcurrencyChange,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LoadConfigRow(
                        label = "Requests",
                        options = listOf("500" to 500, "2.5k" to 2500, "10k" to 10000, "25k" to 25000),
                        selected = uiState.totalRequests,
                        onSelect = onTotalRequestsChange,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LoadConfigRow(
                        label = "Method",
                        options = listOf("GET" to "GET", "POST" to "POST", "HEAD" to "HEAD"),
                        selected = uiState.httpMethod,
                        onSelect = onHttpMethodChange,
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                LiquidGlassButton(
                    text = stringResource(id = R.string.action_start),
                    icon = Icons.Rounded.Bolt,
                    onClick = onStartClick,
                    modifier = Modifier.testTag("start_button"),
                )
            }
        }

        if (uiState.recentLinks.isNotEmpty()) {
            Spacer(modifier = Modifier.height(18.dp))
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.Start,
            ) {
                Text(
                    text = stringResource(id = R.string.recent_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = SubtleSlateText,
                    modifier = Modifier.padding(start = 6.dp, bottom = 8.dp),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    uiState.recentLinks.forEach { link ->
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, GlassBorderMid),
                            modifier = Modifier
                                .height(48.dp)
                                .clip(CircleShape)
                                .clickable { onSelectRecent(link) }
                                .testTag("recent_link_chip"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Public,
                                    contentDescription = null,
                                    tint = PrismAqua,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = link,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = IceWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = SubtleSlateText,
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        SimulationFootnote()
    }
}

@Composable
private fun ActivatingView(
    uiState: StressTestUiState,
    onCancelClick: () -> Unit,
) {
    val activating = uiState.phase as? StressTestPhase.Activating
        ?: StressTestPhase.Activating(progress = 0.0f, stageIndex = 0)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("activating_card"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        OrbitalPulseVisual(
            phase = activating,
            size = 248.dp,
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = stringResource(id = R.string.activating_title),
            style = MaterialTheme.typography.headlineMedium,
            color = IceWhite,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(10.dp))

        TargetDomainPill(host = uiState.displayHost, accentColor = SkyGlow)

        Spacer(modifier = Modifier.height(24.dp))

        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 26.dp,
            strong = true,
            accentRim = SkyGlow,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                LinearProgressIndicator(
                    progress = { activating.progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape),
                    color = PrismAqua,
                    trackColor = Color.White.copy(alpha = 0.12f),
                    strokeCap = StrokeCap.Round,
                )

                ActivationStages.labelResIds.forEachIndexed { index, labelRes ->
                    val isDone = index < activating.stageIndex || activating.progress >= 0.99f
                    val isCurrent = index == activating.stageIndex && !isDone
                    val tint by animateColorAsState(
                        targetValue = when {
                            isDone -> BioMint
                            isCurrent -> PrismAqua
                            else -> SubtleSlateText
                        },
                        animationSpec = tween(250),
                        label = "stage_tint_$index",
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (isDone) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonChecked,
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = stringResource(id = labelRes),
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontWeight = if (isCurrent || isDone) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                            color = if (isCurrent || isDone) IceWhite else SubtleSlateText,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        LiquidGlassButton(
            text = stringResource(id = R.string.action_cancel),
            icon = Icons.Rounded.Close,
            onClick = onCancelClick,
            isDestructive = true,
            modifier = Modifier.testTag("cancel_button"),
        )
    }
}

@Composable
private fun ActivatedView(
    uiState: StressTestUiState,
    onStopClick: () -> Unit,
    onExportJson: (String) -> Unit,
) {
    val activated = uiState.phase as? StressTestPhase.Activated
        ?: StressTestPhase.Activated(elapsedSeconds = 0L, pulseCycles = 1)

    val formattedElapsed = remember(activated.elapsedSeconds) {
        val mins = activated.elapsedSeconds / 60
        val secs = activated.elapsedSeconds % 60
        "%02d:%02d".format(mins, secs)
    }
    val progress = if (activated.totalRequests > 0) {
        (activated.sentCount.toFloat() / activated.totalRequests.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        OrbitalPulseVisual(
            phase = activated,
            size = 216.dp,
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = stringResource(id = R.string.activated_title),
            style = MaterialTheme.typography.displaySmall.copy(fontSize = 30.sp),
            color = IceWhite,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("activated_headline"),
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = stringResource(id = R.string.activated_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = MistText,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 10.dp),
        )

        Spacer(modifier = Modifier.height(14.dp))

        TargetDomainPill(
            host = uiState.displayHost,
            accentColor = BioMint,
            modifier = Modifier.testTag("target_url_pill"),
        )

        Spacer(modifier = Modifier.height(14.dp))

        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape),
            color = if (activated.isComplete) BioMint else ElectricCyan,
            trackColor = Color.White.copy(alpha = 0.10f),
            strokeCap = StrokeCap.Round,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (activated.isComplete) {
                "Completed • ${activated.sentCount} / ${activated.totalRequests} requests"
            } else {
                "Progress • ${activated.sentCount} / ${activated.totalRequests} (${(progress * 100).toInt()}%)"
            },
            style = MaterialTheme.typography.labelMedium,
            color = if (activated.isComplete) BioMint else MistText,
        )

        uiState.dispatchStatus?.let { status ->
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = status,
                style = MaterialTheme.typography.bodyMedium,
                color = if (status.startsWith("Dispatched")) BioMint else CoralRose,
                textAlign = TextAlign.Center,
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Live real load-test telemetry cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MetricGlassTile(
                icon = Icons.Rounded.Timer,
                label = stringResource(id = R.string.metric_elapsed_label),
                value = formattedElapsed,
                accentColor = PrismAqua,
                modifier = Modifier.weight(1f),
            )
            MetricGlassTile(
                icon = Icons.Rounded.CheckCircle,
                label = "Sent / OK",
                value = "${activated.sentCount} / ${activated.successCount}",
                accentColor = BioMint,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MetricGlassTile(
                icon = Icons.Rounded.Bolt,
                label = "RPS",
                value = "%.1f".format(activated.rps),
                accentColor = ElectricCyan,
                modifier = Modifier.weight(1f),
            )
            MetricGlassTile(
                icon = Icons.Rounded.Info,
                label = "Fail / Avg",
                value = "${activated.failedCount} / ${activated.avgLatencyMs.toInt()}ms",
                accentColor = if (activated.failedCount > 0) CoralRose else BioMint,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MetricGlassTile(
                icon = Icons.Rounded.Timer,
                label = "p95 / p99",
                value = "${activated.p95LatencyMs.toInt()} / ${activated.p99LatencyMs.toInt()}ms",
                accentColor = SkyGlow,
                modifier = Modifier.weight(1f),
            )
            MetricGlassTile(
                icon = Icons.Rounded.Info,
                label = "2xx / 4xx / 5xx / Err",
                value = "${activated.status2xx}/${activated.status4xx}/${activated.status5xx}/${activated.networkErrors}",
                accentColor = PrismAqua,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        PulseWaveformCard()

        Spacer(modifier = Modifier.height(16.dp))

        TextButton(
            onClick = {
                val json = """
                    {
                      "target": "${uiState.activeTargetUrl}",
                      "method": "${uiState.httpMethod}",
                      "concurrency": ${uiState.concurrency},
                      "totalRequests": ${activated.totalRequests},
                      "sent": ${activated.sentCount},
                      "ok": ${activated.successCount},
                      "failed": ${activated.failedCount},
                      "rps": ${"%.2f".format(activated.rps)},
                      "avgLatencyMs": ${"%.1f".format(activated.avgLatencyMs)},
                      "p95LatencyMs": ${"%.1f".format(activated.p95LatencyMs)},
                      "p99LatencyMs": ${"%.1f".format(activated.p99LatencyMs)},
                      "status2xx": ${activated.status2xx},
                      "status4xx": ${activated.status4xx},
                      "status5xx": ${activated.status5xx},
                      "networkErrors": ${activated.networkErrors},
                      "elapsedSeconds": ${activated.elapsedSeconds}
                    }
                """.trimIndent()
                onExportJson(json)
            },
        ) {
            Text(
                text = "Copy JSON Report",
                style = MaterialTheme.typography.labelLarge,
                color = ElectricCyan,
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        LiquidGlassButton(
            text = if (activated.isComplete) "Done / New Test" else stringResource(id = R.string.action_stop),
            icon = Icons.Rounded.StopCircle,
            onClick = onStopClick,
            isDestructive = !activated.isComplete,
            modifier = Modifier.testTag("stop_button"),
        )

        Spacer(modifier = Modifier.height(16.dp))

        SimulationFootnote()
    }
}

@Composable
private fun TargetDomainPill(
    host: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = accentColor.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.50f)),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Public,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = host,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = IceWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MetricGlassTile(
    icon: ImageVector,
    label: String,
    value: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    LiquidGlassCard(
        modifier = modifier,
        cornerRadius = 22.dp,
        accentRim = accentColor,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MistText,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = IceWhite,
            )
        }
    }
}

@Composable
private fun SimulationFootnote() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Info,
            contentDescription = null,
            tint = SubtleSlateText,
            modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = stringResource(id = R.string.simulation_note),
            style = MaterialTheme.typography.bodyMedium,
            color = SubtleSlateText,
        )
    }
}

@Composable
private fun <T> LoadConfigRow(
    label: String,
    options: List<Pair<String, T>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MistText,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            options.forEach { (text, value) ->
                val isSelected = value == selected
                Surface(
                    shape = CircleShape,
                    color = if (isSelected) ElectricCyan.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f),
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) ElectricCyan.copy(alpha = 0.7f) else GlassBorderMid,
                    ),
                    modifier = Modifier.clickable { onSelect(value) },
                ) {
                    Text(
                        text = text,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        ),
                        color = if (isSelected) IceWhite else MistText,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
        }
    }
}

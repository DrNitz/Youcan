package com.drnitz.youcan.ui.voice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.drnitz.youcan.YoucanApplication
import com.drnitz.youcan.core.ai.AgendaSnapshotFormatter
import com.drnitz.youcan.core.ai.NaturalLanguageActionParser
import com.drnitz.youcan.core.ai.NeuralVoiceEngine
import com.drnitz.youcan.core.ai.OfflineTextToSpeechManager
import com.drnitz.youcan.core.ai.ParsedVoiceAction
import com.drnitz.youcan.core.ai.SpeechCandidate
import com.drnitz.youcan.core.ai.TimerControlAction
import com.drnitz.youcan.core.ai.VoiceContext
import com.drnitz.youcan.core.ai.VoiceEngine
import com.drnitz.youcan.core.ai.VoiceIntentType
import com.drnitz.youcan.core.ai.VoiceModelDownloadState
import com.drnitz.youcan.core.ai.VoiceSpeechManager
import com.drnitz.youcan.core.util.rememberHapticFeedback
import com.drnitz.youcan.data.local.entity.ExamCountdownEntity
import com.drnitz.youcan.data.repository.VoiceAgendaRepository
import com.drnitz.youcan.domain.model.DailyAgendaSnapshot
import com.drnitz.youcan.service.timer.FocusTimerService
import com.drnitz.youcan.ui.tasks.CustomCalendarPickerDialog
import com.drnitz.youcan.ui.tasks.CustomTimePickerDialog
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

enum class VoiceSheetViewMode {
    LISTENING,
    REVIEW_CREATE,
    AGENDA_VIEW,
    COUNTDOWN_QUERY_VIEW
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceActionSheet(
    initialPushToTalk: Boolean = false,
    useNeuralAsr: Boolean = false,
    onSetNeuralAsrEnabled: (Boolean) -> Unit = {},
    onDismiss: () -> Unit,
    onSaveCountdown: (title: String, targetEpochMillis: Long, subject: String) -> Unit,
    onSaveTask: (title: String, epochDay: Long, priority: String, targetMinutes: Int) -> Unit,
    onSaveReminder: (title: String, hour: Int, minute: Int, epochDay: Long) -> Unit,
    onStartFocus: (subject: String, minutes: Int) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val haptic = rememberHapticFeedback()

    val app = context.applicationContext as YoucanApplication
    val agendaRepository = remember { VoiceAgendaRepository(app.database) }
    val ttsManager = remember { OfflineTextToSpeechManager(context) }
    val isTtsSpeaking by ttsManager.isSpeaking.collectAsState()

    val modelDownloadState by app.voiceModelManager.downloadState.collectAsState()
    val neuralEngineReady = remember(useNeuralAsr, modelDownloadState) {
        useNeuralAsr && modelDownloadState is VoiceModelDownloadState.Ready
    }
    val isPreparingWhisper = remember(useNeuralAsr, modelDownloadState) {
        useNeuralAsr && modelDownloadState !is VoiceModelDownloadState.Ready
    }
    val speechManager: VoiceEngine = remember(neuralEngineReady) {
        if (neuralEngineReady) {
            NeuralVoiceEngine(context, app.voiceModelManager)
        } else {
            VoiceSpeechManager(context)
        }
    }
    val speechState by speechManager.state.collectAsState()

    // Automatically begin initializing Whisper in background when Voice opens
    LaunchedEffect(useNeuralAsr) {
        if (useNeuralAsr && app.voiceModelManager.downloadState.value is VoiceModelDownloadState.NotDownloaded) {
            app.voiceModelManager.startDownload(enableOnReady = true)
        }
    }

    var isManualInputOpen by remember { mutableStateOf(false) }
    var textInput by remember { mutableStateOf("") }
    val textFocusRequester = remember { FocusRequester() }

    LaunchedEffect(isManualInputOpen) {
        if (isManualInputOpen) {
            delay(150L)
            runCatching { textFocusRequester.requestFocus() }
        }
    }

    // Dialog pickers
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    // In-place editable state
    var editableTitle by remember { mutableStateOf("Untitled") }
    var editableIntent by remember { mutableStateOf(VoiceIntentType.COUNTDOWN) }
    var editableDate by remember { mutableStateOf(LocalDate.now().plusDays(1)) }
    var editableHour by remember { mutableIntStateOf(9) }
    var editableMinute by remember { mutableIntStateOf(0) }
    var editablePriority by remember { mutableStateOf("MEDIUM") }
    var editableDuration by remember { mutableIntStateOf(25) }
    var editableSubject by remember { mutableStateOf("") }

    // View mode state machine
    var viewMode by remember { mutableStateOf(VoiceSheetViewMode.LISTENING) }
    var agendaSnapshot by remember { mutableStateOf<DailyAgendaSnapshot?>(null) }
    var countdownQueryResult by remember { mutableStateOf<ExamCountdownEntity?>(null) }
    var querySpokenText by remember { mutableStateOf("") }

    var secondsRemaining by remember { mutableIntStateOf(10) }
    var isTimerActive by remember { mutableStateOf(false) }
    var autoSaveAllowed by remember { mutableStateOf(false) }

    var voiceContext by remember { mutableStateOf(VoiceContext()) }
    var alternativeTranscripts by remember { mutableStateOf<List<String>>(emptyList()) }
    var confidencePrompt by remember { mutableStateOf<String?>(null) }
    var parsedConfidence by remember { mutableFloatStateOf(1.0f) }
    var selectedLanguageOverride by remember { mutableStateOf<String?>(null) }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        voiceContext = agendaRepository.getVoiceContext()
        speechManager.setContext(voiceContext)
    }

    LaunchedEffect(speechManager, voiceContext) {
        speechManager.setContext(voiceContext)
    }

    LaunchedEffect(initialPushToTalk) {
        if (!initialPushToTalk && speechState.isPushToTalk) {
            speechManager.setPushToTalk(false)
        }
    }

    suspend fun handleParsedCandidates(candidates: List<SpeechCandidate>) {
        val parsed = NaturalLanguageActionParser.parseBest(candidates, voiceContext)
        when (parsed.intent) {
            VoiceIntentType.READ_AGENDA -> {
                val snapshot = agendaRepository.getDailyAgendaSnapshot()
                val spoken = AgendaSnapshotFormatter.toSpokenSummary(snapshot)
                agendaSnapshot = snapshot
                querySpokenText = spoken
                viewMode = VoiceSheetViewMode.AGENDA_VIEW
                ttsManager.speak(spoken)
            }
            VoiceIntentType.QUERY_COUNTDOWN -> {
                val countdown = agendaRepository.findCountdown(parsed.title)
                val spoken = AgendaSnapshotFormatter.toSpokenCountdown(countdown, parsed.title)
                countdownQueryResult = countdown
                querySpokenText = spoken
                editableTitle = parsed.title.ifBlank { "Milestone" }
                viewMode = VoiceSheetViewMode.COUNTDOWN_QUERY_VIEW
                ttsManager.speak(spoken)
            }
            VoiceIntentType.CONTROL_TIMER -> {
                when (parsed.timerControlAction) {
                    TimerControlAction.START -> {
                        val subject = parsed.title.ifBlank { "General Study" }
                        onStartFocus(subject, parsed.durationMinutes)
                        Toast.makeText(context, "Started ${parsed.durationMinutes}m focus on $subject!", Toast.LENGTH_SHORT).show()
                        onDismiss()
                    }
                    TimerControlAction.PAUSE -> {
                        FocusTimerService.pauseTimer(context)
                        Toast.makeText(context, "Timer paused", Toast.LENGTH_SHORT).show()
                        onDismiss()
                    }
                    TimerControlAction.RESUME -> {
                        FocusTimerService.resumeTimer(context)
                        Toast.makeText(context, "Timer resumed", Toast.LENGTH_SHORT).show()
                        onDismiss()
                    }
                    TimerControlAction.STOP -> {
                        FocusTimerService.stopTimer(context)
                        Toast.makeText(context, "Timer stopped", Toast.LENGTH_SHORT).show()
                        onDismiss()
                    }
                    TimerControlAction.NONE -> {
                        onStartFocus(parsed.title.ifBlank { "General Study" }, parsed.durationMinutes)
                        onDismiss()
                    }
                }
            }
            else -> {
                editableTitle = parsed.title.ifBlank { "Untitled" }
                editableIntent = parsed.intent
                editableDate = parsed.targetDateTime?.toLocalDate() ?: LocalDate.now().plusDays(1)
                editableHour = parsed.targetDateTime?.hour ?: 9
                editableMinute = parsed.targetDateTime?.minute ?: 0
                editablePriority = parsed.priority
                editableDuration = parsed.durationMinutes
                editableSubject = parsed.subject
                alternativeTranscripts = parsed.matchedAlternatives
                confidencePrompt = parsed.missingSlotPrompt
                parsedConfidence = parsed.confidence

                viewMode = VoiceSheetViewMode.REVIEW_CREATE
                secondsRemaining = 10
                autoSaveAllowed = parsed.isCompleteForAutoSave()
                isTimerActive = autoSaveAllowed
            }
        }
    }

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasAudioPermission = isGranted
        if (isGranted) {
            speechManager.startListening(pushToTalk = initialPushToTalk)
        }
    }

    DisposableEffect(speechManager, isPreparingWhisper) {
        if (hasAudioPermission && !isPreparingWhisper) {
            speechManager.startListening(pushToTalk = initialPushToTalk)
        } else if (!hasAudioPermission) {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
        onDispose {
            speechManager.destroy()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            ttsManager.shutdown()
        }
    }

    // Process speech when sentence is complete (isFinal == true)
    LaunchedEffect(speechState.isFinal) {
        if (speechState.isFinal && speechState.transcript.isNotBlank()) {
            val candidates = speechState.candidates.ifEmpty {
                listOf(SpeechCandidate(speechState.transcript))
            }
            handleParsedCandidates(candidates)
        }
    }

    // 10-Second Auto-save Timer
    LaunchedEffect(isTimerActive, secondsRemaining) {
        if (isTimerActive && secondsRemaining > 0) {
            delay(1000L)
            secondsRemaining -= 1
        } else if (isTimerActive && secondsRemaining == 0) {
            isTimerActive = false
            haptic.heavyClick()
            commitActionDirect(
                intent = editableIntent,
                title = editableTitle,
                date = editableDate,
                hour = editableHour,
                minute = editableMinute,
                subject = editableSubject,
                priority = editablePriority,
                durationMinutes = editableDuration,
                onSaveCountdown = onSaveCountdown,
                onSaveTask = onSaveTask,
                onSaveReminder = onSaveReminder,
                onStartFocus = onStartFocus
            )
            onDismiss()
        }
    }

    // Date Picker Dialog
    if (showDatePicker) {
        CustomCalendarPickerDialog(
            initialDate = editableDate,
            onDateSelected = {
                editableDate = it
                showDatePicker = false
                isTimerActive = false // Pause timer when user modifies date
            },
            onDismiss = { showDatePicker = false }
        )
    }

    // Time Picker Dialog
    if (showTimePicker) {
        CustomTimePickerDialog(
            initialHour = editableHour,
            initialMinute = editableMinute,
            onTimeSelected = { h, m ->
                editableHour = h
                editableMinute = m
                showTimePicker = false
                isTimerActive = false // Pause timer when user modifies time
            },
            onDismiss = { showTimePicker = false }
        )
    }

    ModalBottomSheet(
        onDismissRequest = {
            ttsManager.stop()
            speechManager.stopListening()
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(top = 16.dp, bottom = 20.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when (viewMode) {
                        VoiceSheetViewMode.LISTENING -> "VOICE"
                        VoiceSheetViewMode.AGENDA_VIEW -> "TODAY'S AGENDA"
                        VoiceSheetViewMode.COUNTDOWN_QUERY_VIEW -> "COUNTDOWN QUERY"
                        VoiceSheetViewMode.REVIEW_CREATE -> "EDIT & CONFIRM"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 1.8.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.primary
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (viewMode == VoiceSheetViewMode.LISTENING) {
                        // Offline Whisper Initialization / Toggle Pill beside Auto
                        val neuralChipLabel = when (val st = modelDownloadState) {
                            is VoiceModelDownloadState.NotDownloaded -> "Initializing"
                            is VoiceModelDownloadState.Downloading -> "${(st.progress * 100).toInt()}%"
                            is VoiceModelDownloadState.Verifying -> "Loading..."
                            is VoiceModelDownloadState.Ready -> if (useNeuralAsr) "Whisper ✓" else "Whisper"
                            is VoiceModelDownloadState.Error -> "Offline"
                        }
                        val isNeuralActive = useNeuralAsr && modelDownloadState is VoiceModelDownloadState.Ready
                        Surface(
                            onClick = {
                                haptic.lightClick()
                                when (modelDownloadState) {
                                    is VoiceModelDownloadState.NotDownloaded,
                                    is VoiceModelDownloadState.Error -> {
                                        app.voiceModelManager.startDownload(enableOnReady = true)
                                    }
                                    is VoiceModelDownloadState.Downloading -> {
                                        app.voiceModelManager.cancelDownload()
                                    }
                                    is VoiceModelDownloadState.Verifying -> Unit
                                    is VoiceModelDownloadState.Ready -> {
                                        onSetNeuralAsrEnabled(!useNeuralAsr)
                                    }
                                }
                            },
                            shape = CircleShape,
                            color = if (isNeuralActive) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isNeuralActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )
                        ) {
                            Text(
                                text = neuralChipLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isNeuralActive) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        if (!neuralEngineReady) {
                            val langOptions = listOf<String?>(null, "en-US", "en-PH", "en-GB")
                            val langChipLabel = selectedLanguageOverride ?: "Auto"
                            Surface(
                                onClick = {
                                    haptic.lightClick()
                                    val nextIdx = (langOptions.indexOf(selectedLanguageOverride) + 1) % langOptions.size
                                    val nextLang = langOptions[nextIdx]
                                    selectedLanguageOverride = nextLang
                                    speechManager.setLanguageOverride(nextLang)
                                    speechManager.startListening(pushToTalk = false)
                                },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            ) {
                                Text(
                                    text = langChipLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        IconButton(
                            onClick = { isManualInputOpen = !isManualInputOpen },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Type text",
                                tint = if (isManualInputOpen) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(2.dp))
                    }

                    IconButton(
                        onClick = {
                            ttsManager.stop()
                            speechManager.stopListening()
                            onDismiss()
                        },
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Inline Voice Assistant Initialization Progress / Offline Card
            if (viewMode == VoiceSheetViewMode.LISTENING) {
                when (val dlState = modelDownloadState) {
                    is VoiceModelDownloadState.Downloading -> {
                        val pct = (dlState.progress * 100).toInt()
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AnimatedVoiceWave(
                                            barCount = 3,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxBarHeightDp = 14f,
                                            barWidthDp = 3f
                                        )
                                        Text(
                                            text = "Initializing • Voice assistant loading... $pct%",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Text(
                                        text = "Cancel",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.clickable {
                                            haptic.lightClick()
                                            onSetNeuralAsrEnabled(false)
                                            app.voiceModelManager.cancelDownload()
                                        }
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    progress = { dlState.progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                )
                            }
                        }
                    }
                    is VoiceModelDownloadState.Verifying -> {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AnimatedVoiceWave(
                                        barCount = 3,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxBarHeightDp = 14f,
                                        barWidthDp = 3f
                                    )
                                    Text(
                                        text = "Initializing • Voice assistant loading...",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                )
                            }
                        }
                    }
                    is VoiceModelDownloadState.Error -> {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = dlState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Retry",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.clickable {
                                            haptic.lightClick()
                                            app.voiceModelManager.startDownload(enableOnReady = true)
                                        }
                                    )
                                    Text(
                                        text = "Use System Mic",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.clickable {
                                            haptic.lightClick()
                                            onSetNeuralAsrEnabled(false)
                                        }
                                    )
                                }
                            }
                        }
                    }
                    else -> Unit
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (!hasAudioPermission) {
                Text(
                    text = "Microphone access is required to capture voice notes offline.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Grant Permission")
                }
                return@Column
            }

            when (viewMode) {
                VoiceSheetViewMode.AGENDA_VIEW -> {
                    val snapshot = agendaSnapshot
                    if (snapshot != null) {
                        AgendaSnapshotCard(
                            snapshot = snapshot,
                            spokenText = querySpokenText,
                            isSpeaking = isTtsSpeaking,
                            onToggleTts = {
                                if (isTtsSpeaking) ttsManager.stop() else ttsManager.speak(querySpokenText)
                            },
                            onStartFocusOnTask = { taskTitle ->
                                ttsManager.stop()
                                onStartFocus(taskTitle, 25)
                                onDismiss()
                            },
                            onClose = {
                                ttsManager.stop()
                                onDismiss()
                            }
                        )
                    }
                }
                VoiceSheetViewMode.COUNTDOWN_QUERY_VIEW -> {
                    CountdownQueryResultCard(
                        countdown = countdownQueryResult,
                        queryTitle = editableTitle,
                        spokenText = querySpokenText,
                        isSpeaking = isTtsSpeaking,
                        onToggleTts = {
                            if (isTtsSpeaking) ttsManager.stop() else ttsManager.speak(querySpokenText)
                        },
                        onStartFocus = { subject ->
                            ttsManager.stop()
                            onStartFocus(subject, 25)
                            onDismiss()
                        },
                        onClose = {
                            ttsManager.stop()
                            onDismiss()
                        }
                    )
                }
                VoiceSheetViewMode.LISTENING -> {
                    // STAGE 1: Actively Listening Mode
                // Pulsing Audio Waveform Ring with Dual Mode (Tap or Hold)
                Box(
                    modifier = Modifier.size(96.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val animatedScale by animateFloatAsState(
                        targetValue = if (speechState.isListening) 1f + (speechState.rmsLevel * 0.45f) else 1f,
                        label = "AudioRingScale"
                    )

                    val infiniteTransition = rememberInfiniteTransition(label = "Pulse")
                    val breathScale by infiniteTransition.animateFloat(
                        initialValue = 0.95f,
                        targetValue = 1.05f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(1200, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "Breath"
                    )

                    val ringColor = when {
                        speechState.isProcessing -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)
                        speechState.isPushToTalk -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                        speechState.isListening -> MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                        else -> MaterialTheme.colorScheme.surfaceContainerHighest
                    }

                    Canvas(
                        modifier = Modifier
                            .size(86.dp)
                            .scale(if (speechState.isListening) animatedScale else breathScale)
                    ) {
                        drawCircle(color = ringColor)
                    }

                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    speechState.isProcessing -> MaterialTheme.colorScheme.primary
                                    speechState.isPushToTalk -> MaterialTheme.colorScheme.tertiary
                                    speechState.isListening -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                                }
                            )
                            .voiceMicGestures(
                                onTap = {
                                    if (speechState.isProcessing) return@voiceMicGestures
                                    if (speechState.isListening) {
                                        speechManager.finalizeCurrentTranscript()
                                    } else {
                                        speechManager.startListening(pushToTalk = false)
                                    }
                                },
                                onHoldStart = {
                                    if (speechState.isProcessing) return@voiceMicGestures
                                    haptic.heavyClick()
                                    speechManager.startListening(pushToTalk = true)
                                },
                                onHoldEnd = {
                                    haptic.lightClick()
                                    speechManager.setPushToTalk(false)
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (speechState.isProcessing) {
                            AnimatedVoiceWave(
                                barCount = 4,
                                color = MaterialTheme.colorScheme.onPrimary,
                                maxBarHeightDp = 20f,
                                barWidthDp = 3.5f
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = "Microphone",
                                tint = if (speechState.isListening || speechState.isPushToTalk) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Guide hint for Dual Mode
                Text(
                    text = when {
                        speechState.isProcessing -> "Processing voice..."
                        speechState.isPushToTalk -> "Holding to talk... release when done"
                        speechState.isListening -> "Listening... tap when done or hold to talk"
                        isPreparingWhisper -> "Preparing offline voice assistant..."
                        else -> "Tap to speak • Hold to talk continuously"
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = if (speechState.isPushToTalk || speechState.isProcessing) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = speechState.activeEngineLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center
                    )
                    if (modelDownloadState is VoiceModelDownloadState.Ready) {
                        Text(
                            text = "• Delete Model",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                            modifier = Modifier.clickable {
                                haptic.lightClick()
                                onSetNeuralAsrEnabled(false)
                                app.voiceModelManager.deleteModel()
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Spoken transcript streaming display or animated processing waveform
                AnimatedContent(
                    targetState = Triple(speechState.isProcessing, speechState.transcript, speechState.isListening),
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "TranscriptDisplay"
                ) { (processing, text, listening) ->
                    when {
                        processing && text.isBlank() -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                AnimatedVoiceWave(
                                    barCount = 9,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxBarHeightDp = 30f,
                                    barWidthDp = 4.5f
                                )
                            }
                        }
                        text.isBlank() -> {
                            Text(
                                text = if (listening) "Say e.g. \"Set me a countdown on Feb 12 2027\""
                                else if (isPreparingWhisper) "One moment while your voice assistant loads"
                                else "Ready to listen",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                        else -> {
                            Text(
                                text = "\"$text\"",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    lineHeight = 24.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }
                }

                // Allow instant finalize only during active Tap-mode capture (never while processing)
                if (!speechState.isProcessing && ((speechState.isListening && !speechState.isPushToTalk) || speechState.transcript.isNotBlank())) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = {
                            speechManager.finalizeCurrentTranscript()
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    ) {
                        Icon(imageVector = Icons.Default.Done, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Done Speaking")
                    }
                }

                // Friendly message with retry or keyboard option
                if (speechState.error != null && speechState.transcript.isBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = speechState.error ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { speechManager.startListening(pushToTalk = false) },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Retry Mic", style = MaterialTheme.typography.labelSmall)
                        }
                        Button(
                            onClick = { isManualInputOpen = true },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Type with Keyboard", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                // Manual Text / Gboard Voice Input Card
                AnimatedVisibility(visible = isManualInputOpen || (speechState.error != null && speechState.transcript.isBlank())) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp)
                    ) {
                        Text(
                            text = "TYPE OR USE KEYBOARD MIC",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                        OutlinedTextField(
                            value = textInput,
                            onValueChange = { textInput = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(textFocusRequester),
                            placeholder = { Text("e.g. Set a countdown on Feb 12 2027") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            trailingIcon = {
                                if (textInput.isNotBlank()) {
                                    IconButton(onClick = {
                                        speechManager.setManualTranscript(textInput)
                                        isManualInputOpen = false
                                    }) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Send,
                                            contentDescription = "Parse",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = {
                                if (textInput.isNotBlank()) {
                                    speechManager.setManualTranscript(textInput)
                                    isManualInputOpen = false
                                }
                            }),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Quick Query Suggestion Chips (always visible without cropping)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "What's my plan today?",
                        "How many days left until finals?",
                        "Start 25m focus on Physics",
                        "Pause timer"
                    ).forEach { suggestion ->
                        Surface(
                            onClick = {
                                speechManager.setManualTranscript(suggestion)
                                isManualInputOpen = false
                            },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )
                        ) {
                            Text(
                                text = suggestion,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                }
                VoiceSheetViewMode.REVIEW_CREATE -> {
                    // STAGE 2: Interactive In-Place Editor Review Card (Sentence Finished!)
                    // Airtight pointerInput intercept: ANY touch anywhere in this container immediately freezes the timer!
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    if (event.changes.any { it.pressed }) {
                                        isTimerActive = false
                                    }
                                }
                            }
                        },
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    val bannerMessage = confidencePrompt ?: if (parsedConfidence < 0.75f) {
                        "Auto-save paused — please verify the fields below."
                    } else null

                    if (bannerMessage != null) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = bannerMessage,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }

                    if (alternativeTranscripts.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "ALTERNATIVE TRANSCRIPTS",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                alternativeTranscripts.forEach { alt ->
                                    Surface(
                                        onClick = {
                                            haptic.lightClick()
                                            isTimerActive = false
                                            coroutineScope.launch {
                                                handleParsedCandidates(listOf(SpeechCandidate(alt, 1.0f)))
                                            }
                                        },
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                        border = BorderStroke(
                                            1.dp,
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                        )
                                    ) {
                                        Text(
                                            text = alt,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Type Switcher Row (Pill tabs)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val types = listOf(
                            VoiceIntentType.COUNTDOWN to "Countdown",
                            VoiceIntentType.TASK to "Task",
                            VoiceIntentType.REMINDER to "Reminder",
                            VoiceIntentType.FOCUS_TIMER to "Focus"
                        )
                        types.forEach { (type, label) ->
                            val isSelected = editableIntent == type
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceContainerHighest
                                    )
                                    .clickable {
                                        haptic.lightClick()
                                        editableIntent = type
                                        isTimerActive = false // Pause timer on edit
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Editable Title Field
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "TITLE",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        OutlinedTextField(
                            value = editableTitle,
                            onValueChange = {
                                editableTitle = it
                                isTimerActive = false // Pause timer when typing
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { if (it.isFocused) isTimerActive = false },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            trailingIcon = {
                                if (editableTitle.isNotBlank()) {
                                    IconButton(onClick = {
                                        editableTitle = ""
                                        isTimerActive = false
                                    }) {
                                        Icon(
                                            imageVector = Icons.Default.Clear,
                                            contentDescription = "Clear",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                            )
                        )
                    }

                    // Interactive Date & Time Chips
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "DATE & TIME",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Date chip
                            val dateFormatter = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy")
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                    .clickable {
                                        haptic.lightClick()
                                        isTimerActive = false
                                        showDatePicker = true
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = "📅 ${editableDate.format(dateFormatter)}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            // Time chip
                            val timeStr = String.format("%02d:%02d %s",
                                if (editableHour == 0 || editableHour == 12) 12 else editableHour % 12,
                                editableMinute,
                                if (editableHour >= 12) "PM" else "AM"
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                    .clickable {
                                        haptic.lightClick()
                                        isTimerActive = false
                                        showTimePicker = true
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "⏰ $timeStr",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    // Subheading / Extra details based on intent
                    if (editableIntent == VoiceIntentType.COUNTDOWN) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "SUBJECT / SUBHEADING",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            OutlinedTextField(
                                value = editableSubject,
                                onValueChange = {
                                    editableSubject = it
                                    isTimerActive = false
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged { if (it.isFocused) isTimerActive = false },
                                singleLine = true,
                                placeholder = { Text("e.g. Anatomy Exam, Semester Finals") },
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                                )
                            )
                        }
                    } else if (editableIntent == VoiceIntentType.TASK) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "PRIORITY",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf("LOW", "MEDIUM", "HIGH").forEach { p ->
                                    val isSelected = editablePriority.equals(p, ignoreCase = true)
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                                else MaterialTheme.colorScheme.surfaceContainerHighest
                                            )
                                            .clickable {
                                                haptic.lightClick()
                                                editablePriority = p
                                                isTimerActive = false
                                            }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = p,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                                            else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 10-Second Auto-save Progress Bar (only when title, day/date, and time are complete)
                    Spacer(modifier = Modifier.height(4.dp))
                    if (autoSaveAllowed) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isTimerActive) "Auto-saving in ${secondsRemaining}s • Tap to pause"
                                    else "Auto-save paused • Review and save when ready",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isTimerActive) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Surface(
                                    onClick = {
                                        haptic.lightClick()
                                        isTimerActive = !isTimerActive
                                        if (isTimerActive && secondsRemaining <= 0) {
                                            secondsRemaining = 10
                                        }
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHighest
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (isTimerActive) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                            contentDescription = null,
                                            modifier = Modifier.size(12.dp),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (isTimerActive) "Pause" else "Resume",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }

                            LinearProgressIndicator(
                                progress = { if (isTimerActive) (10 - secondsRemaining) / 10f else 0f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp)),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            )
                        }
                    } else {
                        Text(
                            text = "Complete missing details above, then tap Save.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Action Buttons: Cancel & Save Now
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                isTimerActive = false
                                onDismiss()
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Cancel")
                        }

                        Button(
                            onClick = {
                                isTimerActive = false
                                haptic.heavyClick()
                                commitActionDirect(
                                    intent = editableIntent,
                                    title = editableTitle,
                                    date = editableDate,
                                    hour = editableHour,
                                    minute = editableMinute,
                                    subject = editableSubject,
                                    priority = editablePriority,
                                    durationMinutes = editableDuration,
                                    onSaveCountdown = onSaveCountdown,
                                    onSaveTask = onSaveTask,
                                    onSaveReminder = onSaveReminder,
                                    onStartFocus = onStartFocus
                                )
                                onDismiss()
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            )
                        ) {
                            Text("Save Now")
                        }
                    }
                }
            }
        }
    }
}
}

private fun commitActionDirect(
    intent: VoiceIntentType,
    title: String,
    date: LocalDate,
    hour: Int,
    minute: Int,
    subject: String,
    priority: String,
    durationMinutes: Int,
    onSaveCountdown: (title: String, targetEpochMillis: Long, subject: String) -> Unit,
    onSaveTask: (title: String, epochDay: Long, priority: String, targetMinutes: Int) -> Unit,
    onSaveReminder: (title: String, hour: Int, minute: Int, epochDay: Long) -> Unit,
    onStartFocus: (subject: String, minutes: Int) -> Unit
) {
    val finalTitle = title.ifBlank { "Untitled" }
    val dateTime = LocalDateTime.of(date, LocalTime.of(hour, minute))
    val epochMillis = dateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val epochDay = date.toEpochDay()

    when (intent) {
        VoiceIntentType.COUNTDOWN -> {
            onSaveCountdown(finalTitle, epochMillis, subject.trim())
        }
        VoiceIntentType.TASK -> {
            onSaveTask(finalTitle, epochDay, priority, durationMinutes)
        }
        VoiceIntentType.REMINDER -> {
            onSaveReminder(finalTitle, hour, minute, epochDay)
        }
        VoiceIntentType.FOCUS_TIMER -> {
            onStartFocus(finalTitle, durationMinutes)
        }
        VoiceIntentType.CONTROL_TIMER,
        VoiceIntentType.READ_AGENDA,
        VoiceIntentType.QUERY_COUNTDOWN,
        VoiceIntentType.UNKNOWN -> {
            onSaveTask(finalTitle, epochDay, priority, 0)
        }
    }
}

@Composable
private fun AnimatedVoiceWave(
    barCount: Int = 5,
    color: Color,
    maxBarHeightDp: Float = 24f,
    barWidthDp: Float = 3.5f
) {
    val infiniteTransition = rememberInfiniteTransition(label = "VoiceWave")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "VoiceWavePhase"
    )

    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.height(maxBarHeightDp.dp)
    ) {
        val center = (barCount - 1) / 2f
        for (i in 0 until barCount) {
            val wave = (sin(phase + i * 0.85f) + 1f) * 0.5f
            val envelope = if (barCount >= 5) {
                val dist = abs(i - center) / center.coerceAtLeast(1f)
                1f - (dist * 0.35f)
            } else {
                1f
            }
            val heightDp = (5f + wave * (maxBarHeightDp - 5f) * envelope).coerceAtLeast(4f)
            Box(
                modifier = Modifier
                    .width(barWidthDp.dp)
                    .height(heightDp.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.65f + 0.35f * wave))
            )
        }
    }
}

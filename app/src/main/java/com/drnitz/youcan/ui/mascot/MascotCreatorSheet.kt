package com.drnitz.youcan.ui.mascot

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drnitz.youcan.core.ai.MascotModelsDownloadState
import com.drnitz.youcan.core.ai.OnnxMascotProcessor
import com.drnitz.youcan.core.util.rememberHapticFeedback
import com.drnitz.youcan.domain.model.MascotCartoonStyle
import com.drnitz.youcan.domain.model.MascotItem
import com.drnitz.youcan.domain.model.MascotRelationship
import com.drnitz.youcan.domain.model.MascotTone
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Interactive ONNX Mascot Creator Dialog.
 *
 * Uses a non-swipe-dismissible Dialog container instead of a draggable bottom sheet so
 * photo panning, pinch-zooming, and mask touch-up strokes never fight sheet dismissal.
 */
@Composable
fun MascotCreatorSheet(
    viewModel: MascotViewModel,
    onDismiss: () -> Unit,
    onMascotCreated: (MascotItem) -> Unit
) {
    val creatorState by viewModel.creatorState.collectAsStateWithLifecycle()
    val modelState by viewModel.modelDownloadState.collectAsStateWithLifecycle()

    MascotCreatorDialogContent(
        creatorState = creatorState,
        modelState = modelState,
        onDismiss = {
            viewModel.resetCreator()
            onDismiss()
        },
        onDownloadModels = viewModel::downloadCoreModels,
        onLoadPhoto = viewModel::loadSourcePhoto,
        onCropChanged = viewModel::updateCrop,
        onStyleSelected = viewModel::setStyle,
        onGeneratePreview = viewModel::generatePreview,
        onReturnToCrop = viewModel::returnToCrop,
        onBrushModeChanged = viewModel::setBrushMode,
        onBrushStroke = { nx, ny -> viewModel.applyMaskBrushStroke(nx, ny) },
        onStickerOutlineChanged = viewModel::setStickerOutline,
        onSaveMascot = { name, rel, tone, line ->
            viewModel.saveCreatedMascot(
                name = name,
                relationship = rel,
                tone = tone,
                customLine = line,
                onSaved = onMascotCreated
            )
        }
    )
}

@Composable
private fun MascotCreatorDialogContent(
    creatorState: MascotCreatorUiState,
    modelState: MascotModelsDownloadState,
    onDismiss: () -> Unit,
    onDownloadModels: () -> Unit,
    onLoadPhoto: (Uri) -> Unit,
    onCropChanged: (Float, Float, Float) -> Unit,
    onStyleSelected: (MascotCartoonStyle) -> Unit,
    onGeneratePreview: () -> Unit,
    onReturnToCrop: () -> Unit,
    onBrushModeChanged: (MascotBrushMode) -> Unit,
    onBrushStroke: (Float, Float) -> Unit,
    onStickerOutlineChanged: (Boolean) -> Unit,
    onSaveMascot: (String, MascotRelationship, MascotTone, String) -> Unit
) {
    val haptic = rememberHapticFeedback()
    val scrollState = rememberScrollState()
    var isCanvasInteracting by remember { mutableStateOf(false) }

    var selectedRelationship by remember { mutableStateOf(MascotRelationship.MOM) }
    var nameText by remember { mutableStateOf(MascotRelationship.MOM.defaultName) }
    var selectedTone by remember { mutableStateOf(MascotRelationship.MOM.defaultTone) }
    var customLineText by remember { mutableStateOf("") }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            onLoadPhoto(uri)
        }
    }

    val screenHeightDp = LocalConfiguration.current.screenHeightDp

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .widthIn(max = 520.dp)
                .heightIn(max = (screenHeightDp * 0.90f).dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 8.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "CREATE CUSTOM MASCOT",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Turn Any Photo Into a Cartoon Buddy",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(scrollState, enabled = !isCanvasInteracting)
                        .padding(bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (modelState !is MascotModelsDownloadState.Ready) {
                        OnnxModelsBanner(
                            state = modelState,
                            onDownloadClick = onDownloadModels
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            haptic.lightClick()
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (creatorState.sourceBitmap == null) {
                                "Choose Photo (Person, Pet, Anyone)"
                            } else {
                                "Change Photo"
                            },
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    if (creatorState.errorMessage != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = creatorState.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    val sourceBitmap = creatorState.sourceBitmap
                    if (sourceBitmap != null) {
                        val processed = creatorState.processedResult

                        if (processed == null) {
                            Text(
                                text = "1. Frame Subject (1:1 • 512×512 PNG)",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Drag or pinch inside the frame to center the face or pet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                SquareCropPreview(
                                    bitmap = sourceBitmap,
                                    centerXNorm = creatorState.cropCenterX,
                                    centerYNorm = creatorState.cropCenterY,
                                    zoom = creatorState.cropZoom,
                                    onCropChanged = onCropChanged,
                                    onInteractionActive = { active -> isCanvasInteracting = active },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .widthIn(max = 310.dp)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Zoom",
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.width(48.dp)
                                )
                                Slider(
                                    value = creatorState.cropZoom,
                                    onValueChange = {
                                        onCropChanged(creatorState.cropCenterX, creatorState.cropCenterY, it)
                                    },
                                    valueRange = 1f..3.0f,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            StyleSelectorRow(
                                selectedStyle = creatorState.style,
                                onSelectStyle = onStyleSelected
                            )

                            Button(
                                onClick = {
                                    haptic.standardClick()
                                    onGeneratePreview()
                                },
                                enabled = !creatorState.isProcessing,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                if (creatorState.isProcessing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(creatorState.statusMessage ?: "Processing with ONNX...")
                                } else {
                                    Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (creatorState.style == MascotCartoonStyle.STICKER_ORIGINAL) {
                                            "Remove Background (Clean Cutout)"
                                        } else {
                                            "Cartoonize & Remove Background"
                                        },
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "2. Transparent Preview (${OnnxMascotProcessor.CANONICAL_SIZE}×${OnnxMascotProcessor.CANONICAL_SIZE})",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                )
                                OutlinedButton(
                                    onClick = onReturnToCrop,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Re-crop", style = MaterialTheme.typography.labelSmall)
                                }
                            }

                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                TransparentResultCanvas(
                                    bitmap = processed.fullBitmap,
                                    brushMode = creatorState.brushMode,
                                    isProcessing = creatorState.isProcessing,
                                    statusMessage = creatorState.statusMessage,
                                    onStroke = onBrushStroke,
                                    onInteractionActive = { active -> isCanvasInteracting = active },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .widthIn(max = 310.dp)
                                )
                            }

                            if (processed.lowConfidenceWarning) {
                                Text(
                                    text = "Tip: If edges look rough, use Erase BG / Restore below or tap Re-crop.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilterChip(
                                    selected = creatorState.brushMode == MascotBrushMode.NONE,
                                    onClick = { onBrushModeChanged(MascotBrushMode.NONE) },
                                    label = { Text("Preview") }
                                )
                                FilterChip(
                                    selected = creatorState.brushMode == MascotBrushMode.ERASE,
                                    onClick = { onBrushModeChanged(MascotBrushMode.ERASE) },
                                    leadingIcon = { Icon(Icons.Rounded.Brush, null, Modifier.size(15.dp)) },
                                    label = { Text("Erase BG") }
                                )
                                FilterChip(
                                    selected = creatorState.brushMode == MascotBrushMode.RESTORE,
                                    onClick = { onBrushModeChanged(MascotBrushMode.RESTORE) },
                                    leadingIcon = { Icon(Icons.Rounded.Brush, null, Modifier.size(15.dp)) },
                                    label = { Text("Restore") }
                                )
                                OutlinedButton(
                                    onClick = {
                                        onBrushModeChanged(MascotBrushMode.NONE)
                                        onGeneratePreview()
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Rounded.Refresh, null, Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Re-run")
                                }
                            }

                            StyleSelectorRow(
                                selectedStyle = creatorState.style,
                                onSelectStyle = onStyleSelected
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Die-Cut Sticker Border",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                    Text(
                                        text = "Clean white outline around transparent cutout",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = creatorState.stickerOutlineEnabled,
                                    onCheckedChange = onStickerOutlineChanged
                                )
                            }

                            Text(
                                text = "3. Who Is This?",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )

                            val relationships = remember {
                                listOf(
                                    MascotRelationship.MOM,
                                    MascotRelationship.DAD,
                                    MascotRelationship.SIBLING,
                                    MascotRelationship.PET,
                                    MascotRelationship.FRIEND,
                                    MascotRelationship.BOSS,
                                    MascotRelationship.TRAINER,
                                    MascotRelationship.SELF,
                                    MascotRelationship.OTHER
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                relationships.forEach { rel ->
                                    FilterChip(
                                        selected = selectedRelationship == rel,
                                        onClick = {
                                            val prevDefault = selectedRelationship.defaultName
                                            selectedRelationship = rel
                                            selectedTone = rel.defaultTone
                                            if (nameText.isBlank() || nameText == prevDefault) {
                                                nameText = rel.defaultName
                                            }
                                        },
                                        label = { Text(rel.label) }
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = nameText,
                                onValueChange = { nameText = it },
                                label = { Text("Character Name (e.g., Mom, Bruno, Coach)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MascotTone.entries.forEach { tone ->
                                    FilterChip(
                                        selected = selectedTone == tone,
                                        onClick = { selectedTone = tone },
                                        label = { Text(tone.label) }
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = customLineText,
                                onValueChange = { customLineText = it },
                                label = { Text("Custom Reminder Line (optional)") },
                                placeholder = { Text("e.g. Put Reels away and finish your study block!") },
                                maxLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Button(
                                onClick = {
                                    haptic.success()
                                    onSaveMascot(nameText, selectedRelationship, selectedTone, customLineText)
                                },
                                enabled = !creatorState.isProcessing,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Set as Active Mascot", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OnnxModelsBanner(
    state: MascotModelsDownloadState,
    onDownloadClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "Offline ONNX AI Engine (~10 MB)",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "One-time download for U2-NetP background removal & White-Box Cartoonizer. Costs \$0 and runs 100% offline.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
            )
            Spacer(modifier = Modifier.height(10.dp))

            when (state) {
                is MascotModelsDownloadState.Downloading -> {
                    LinearProgressIndicator(
                        progress = { state.progress },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Downloading ${state.currentModelName}... ${(state.progress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                is MascotModelsDownloadState.Error -> {
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(onClick = onDownloadClick, shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Rounded.Download, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Retry Download")
                    }
                }
                else -> {
                    Button(onClick = onDownloadClick, shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Rounded.Download, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Download Offline ONNX Models")
                    }
                }
            }
        }
    }
}

@Composable
private fun StyleSelectorRow(
    selectedStyle: MascotCartoonStyle,
    onSelectStyle: (MascotCartoonStyle) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "Style",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MascotCartoonStyle.entries.forEach { style ->
                FilterChip(
                    selected = selectedStyle == style,
                    onClick = { onSelectStyle(style) },
                    label = { Text(style.label) }
                )
            }
        }
        Text(
            text = selectedStyle.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SquareCropPreview(
    bitmap: Bitmap,
    centerXNorm: Float,
    centerYNorm: Float,
    zoom: Float,
    onCropChanged: (Float, Float, Float) -> Unit,
    onInteractionActive: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val imgBitmap = remember(bitmap) { bitmap.asImageBitmap() }
    val latestCx by rememberUpdatedState(centerXNorm)
    val latestCy by rememberUpdatedState(centerYNorm)
    val latestZoom by rememberUpdatedState(zoom)
    val latestOnCropChanged by rememberUpdatedState(onCropChanged)
    val latestOnInteraction by rememberUpdatedState(onInteractionActive)

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF121417))
            .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
            // Keyed only on bitmap so gesture tracking never restarts mid-drag when center/zoom update
            .pointerInput(bitmap) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    latestOnInteraction(true)
                    try {
                        do {
                            val event = awaitPointerEvent()
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            if (zoomChange != 1f || panChange != Offset.Zero) {
                                val newZoom = (latestZoom * zoomChange).coerceIn(1f, 3.0f)
                                val w = bitmap.width.toFloat().coerceAtLeast(1f)
                                val h = bitmap.height.toFloat().coerceAtLeast(1f)
                                val cropSide = min(w, h) / newZoom
                                val viewW = size.width.toFloat().coerceAtLeast(1f)
                                val viewH = size.height.toFloat().coerceAtLeast(1f)

                                val halfX = (cropSide / 2f) / w
                                val halfY = (cropSide / 2f) / h
                                val dx = -(panChange.x / viewW) * (cropSide / w)
                                val dy = -(panChange.y / viewH) * (cropSide / h)

                                val newCx = (latestCx + dx).coerceIn(halfX, 1f - halfX)
                                val newCy = (latestCy + dy).coerceIn(halfY, 1f - halfY)
                                latestOnCropChanged(newCx, newCy, newZoom)
                            }
                            event.changes.forEach { change ->
                                if (change.positionChanged()) {
                                    change.consume()
                                }
                            }
                        } while (event.changes.any { it.pressed })
                    } finally {
                        latestOnInteraction(false)
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = bitmap.width.toFloat()
            val h = bitmap.height.toFloat()
            val baseSide = min(w, h)
            val cropSide = (baseSide / zoom.coerceIn(1f, 3.0f)).coerceIn(64f, baseSide)
            val half = cropSide / 2f
            val cx = (centerXNorm * w).coerceIn(half, w - half)
            val cy = (centerYNorm * h).coerceIn(half, h - half)
            val srcLeft = (cx - half).roundToInt().coerceIn(0, (w - cropSide).roundToInt())
            val srcTop = (cy - half).roundToInt().coerceIn(0, (h - cropSide).roundToInt())
            val sideInt = cropSide.roundToInt().coerceAtLeast(1)

            drawImage(
                image = imgBitmap,
                srcOffset = IntOffset(srcLeft, srcTop),
                srcSize = IntSize(sideInt, sideInt),
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt())
            )

            val guideRadius = size.minDimension * 0.41f
            drawCircle(
                color = Color.White.copy(alpha = 0.55f),
                radius = guideRadius,
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )
        }
    }
}

@Composable
private fun TransparentResultCanvas(
    bitmap: Bitmap,
    brushMode: MascotBrushMode,
    isProcessing: Boolean,
    statusMessage: String?,
    onStroke: (normX: Float, normY: Float) -> Unit,
    onInteractionActive: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val imgBitmap = remember(bitmap) { bitmap.asImageBitmap() }
    val latestOnStroke by rememberUpdatedState(onStroke)
    val latestOnInteraction by rememberUpdatedState(onInteractionActive)

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(20.dp))
            .border(1.5.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
            .then(
                if (brushMode != MascotBrushMode.NONE) {
                    Modifier.pointerInput(brushMode) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            latestOnInteraction(true)
                            try {
                                val nx0 = (down.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                val ny0 = (down.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                latestOnStroke(nx0, ny0)

                                do {
                                    val event = awaitPointerEvent()
                                    event.changes.forEach { change ->
                                        if (change.pressed && change.positionChanged()) {
                                            val nx = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                            val ny = (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                            latestOnStroke(nx, ny)
                                            change.consume()
                                        }
                                    }
                                } while (event.changes.any { it.pressed })
                            } finally {
                                latestOnInteraction(false)
                            }
                        }
                    }
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cell = 18.dp.toPx()
            val cols = (size.width / cell).toInt() + 1
            val rows = (size.height / cell).toInt() + 1
            val light = Color(0xFFE5E7EB)
            val dark = Color(0xFFD1D5DB)
            for (r in 0..rows) {
                for (c in 0..cols) {
                    drawRect(
                        color = if ((r + c) % 2 == 0) light else dark,
                        topLeft = Offset(c * cell, r * cell),
                        size = Size(cell, cell)
                    )
                }
            }
        }

        Image(
            bitmap = imgBitmap,
            contentDescription = "Transparent Cartoon Mascot Preview",
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )

        if (isProcessing) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.35f)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = Color.White)
                    if (!statusMessage.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(statusMessage, color = Color.White, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

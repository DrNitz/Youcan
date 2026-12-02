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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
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
 * Adapts cleanly across compact phones, landscape phones, and tablets, with continuous
 * mask segment brushing, adjustable brush size, stroke undo, and contrast grid switching.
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
        onBrushRadiusChanged = viewModel::setBrushRadius,
        onToggleCheckerboard = viewModel::toggleCheckerboardBackdrop,
        onStrokeStart = viewModel::beginMaskStroke,
        onStrokeSegment = viewModel::applyMaskBrushSegment,
        onStrokeEnd = viewModel::commitMaskStroke,
        onUndoStroke = viewModel::undoLastMaskStroke,
        onStickerOutlineChanged = viewModel::setStickerOutline,
        onSaveMascot = { name, rel, tone, messages ->
            viewModel.saveCreatedMascot(
                name = name,
                relationship = rel,
                tone = tone,
                customMessages = messages,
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
    onBrushRadiusChanged: (Float) -> Unit,
    onToggleCheckerboard: () -> Unit,
    onStrokeStart: () -> Unit,
    onStrokeSegment: (Float, Float, Float, Float) -> Unit,
    onStrokeEnd: () -> Unit,
    onUndoStroke: () -> Unit,
    onStickerOutlineChanged: (Boolean) -> Unit,
    onSaveMascot: (String, MascotRelationship, MascotTone, List<String>) -> Unit
) {
    val haptic = rememberHapticFeedback()
    var isCanvasInteracting by remember { mutableStateOf(false) }

    var selectedRelationship by remember { mutableStateOf(MascotRelationship.MOM) }
    var nameText by remember { mutableStateOf(MascotRelationship.MOM.defaultName) }
    var selectedTone by remember { mutableStateOf(MascotRelationship.MOM.defaultTone) }
    var customMessages by remember { mutableStateOf<List<String>>(emptyList()) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            onLoadPhoto(uri)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false,
            decorFitsSystemWindows = false
        )
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .imePadding(),
            contentAlignment = Alignment.Center
        ) {
            val availW = maxWidth
            val availH = maxHeight
            val isPhoneLandscape = availW > availH && availH < 520.dp
            val isLargeTablet = availW >= 840.dp && availH >= 520.dp
            val isMediumSplit = (availW in 600.dp..839.dp) || isPhoneLandscape
            val useTwoPane = (isLargeTablet || isMediumSplit) && creatorState.sourceBitmap != null

            val dialogMaxWidth = when {
                isLargeTablet -> 920.dp
                useTwoPane -> 760.dp
                else -> 500.dp
            }
            val outerPadH = if (availW < 600.dp) 10.dp else 20.dp
            val outerPadV = if (availH < 640.dp) 8.dp else 16.dp
            val innerPad = if (availW < 600.dp) 14.dp else 20.dp

            val canvasMaxSize: Dp = when {
                isLargeTablet -> min(340f, availH.value * 0.50f).dp
                useTwoPane -> min(280f, availH.value * 0.56f).dp
                availH < 640.dp -> 210.dp
                else -> min(256f, availH.value * 0.34f).dp
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = outerPadH, vertical = outerPadV)
                    .widthIn(max = dialogMaxWidth)
                    .heightIn(max = (availH * 0.94f)),
                shape = RoundedCornerShape(if (availW < 600.dp) 22.dp else 28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 8.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = innerPad, vertical = if (availH < 640.dp) 12.dp else 16.dp)
                ) {
                    // Compact Top Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Create Your Buddy",
                                style = if (availW < 600.dp) {
                                    MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                } else {
                                    MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                                }
                            )
                            Text(
                                text = "Turn a photo into a clean transparent cutout",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close creator")
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (useTwoPane) {
                        // Adaptive Two-Pane Studio for Tablets & Landscape Phones
                        val sourceBitmap = creatorState.sourceBitmap!!
                        val processed = creatorState.processedResult

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false),
                            horizontalArrangement = Arrangement.spacedBy(if (isLargeTablet) 24.dp else 16.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            // Left Pane: Photo Stage & Erase Tools stay visible without scrolling away
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .verticalScroll(rememberScrollState(), enabled = !isCanvasInteracting),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CreatorPhotoPickerAndTip(
                                    hasSource = true,
                                    modelState = modelState,
                                    errorMessage = creatorState.errorMessage,
                                    onPickPhoto = {
                                        haptic.lightClick()
                                        photoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    onDownloadModels = onDownloadModels
                                )

                                if (processed == null) {
                                    CropStageSection(
                                        sourceBitmap = sourceBitmap,
                                        creatorState = creatorState,
                                        canvasMaxSize = canvasMaxSize,
                                        onCropChanged = onCropChanged,
                                        onInteractionActive = { isCanvasInteracting = it },
                                        onGeneratePreview = {
                                            haptic.standardClick()
                                            onGeneratePreview()
                                        }
                                    )
                                } else {
                                    CutoutAndBrushStageSection(
                                        creatorState = creatorState,
                                        canvasMaxSize = canvasMaxSize,
                                        onReturnToCrop = onReturnToCrop,
                                        onBrushModeChanged = onBrushModeChanged,
                                        onBrushRadiusChanged = onBrushRadiusChanged,
                                        onToggleCheckerboard = onToggleCheckerboard,
                                        onUndoStroke = onUndoStroke,
                                        onReRun = {
                                            onBrushModeChanged(MascotBrushMode.NONE)
                                            onGeneratePreview()
                                        },
                                        onStrokeStart = onStrokeStart,
                                        onStrokeSegment = onStrokeSegment,
                                        onStrokeEnd = onStrokeEnd,
                                        onInteractionActive = { isCanvasInteracting = it }
                                    )
                                }
                            }

                            // Right Pane: Style, Identity, Custom Messages & Save
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (processed == null) {
                                    StyleSelectorRow(
                                        selectedStyle = creatorState.style,
                                        onSelectStyle = onStyleSelected
                                    )
                                    Text(
                                        text = "Crop the subject cleanly on the left, then run background removal.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    CreatorPersonalizationSection(
                                        selectedStyle = creatorState.style,
                                        stickerOutlineEnabled = creatorState.stickerOutlineEnabled,
                                        isProcessing = creatorState.isProcessing,
                                        selectedRelationship = selectedRelationship,
                                        nameText = nameText,
                                        selectedTone = selectedTone,
                                        customMessages = customMessages,
                                        onSelectStyle = onStyleSelected,
                                        onStickerOutlineChanged = onStickerOutlineChanged,
                                        onRelationshipSelected = { rel ->
                                            val prevDefault = selectedRelationship.defaultName
                                            selectedRelationship = rel
                                            selectedTone = rel.defaultTone
                                            if (nameText.isBlank() || nameText == prevDefault) {
                                                nameText = rel.defaultName
                                            }
                                        },
                                        onNameChanged = { nameText = it },
                                        onToneSelected = { selectedTone = it },
                                        onCustomMessagesChanged = { customMessages = it },
                                        onSave = {
                                            haptic.success()
                                            onSaveMascot(nameText, selectedRelationship, selectedTone, customMessages)
                                        }
                                    )
                                }
                            }
                        }
                    } else {
                        // Single-Column Layout tuned for Compact Phones (canvas sized so tools fit comfortably)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState(), enabled = !isCanvasInteracting),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CreatorPhotoPickerAndTip(
                                hasSource = creatorState.sourceBitmap != null,
                                modelState = modelState,
                                errorMessage = creatorState.errorMessage,
                                onPickPhoto = {
                                    haptic.lightClick()
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onDownloadModels = onDownloadModels
                            )

                            val sourceBitmap = creatorState.sourceBitmap
                            if (sourceBitmap != null) {
                                val processed = creatorState.processedResult
                                if (processed == null) {
                                    CropStageSection(
                                        sourceBitmap = sourceBitmap,
                                        creatorState = creatorState,
                                        canvasMaxSize = canvasMaxSize,
                                        onCropChanged = onCropChanged,
                                        onInteractionActive = { isCanvasInteracting = it },
                                        onGeneratePreview = {
                                            haptic.standardClick()
                                            onGeneratePreview()
                                        }
                                    )
                                    StyleSelectorRow(
                                        selectedStyle = creatorState.style,
                                        onSelectStyle = onStyleSelected
                                    )
                                } else {
                                    CutoutAndBrushStageSection(
                                        creatorState = creatorState,
                                        canvasMaxSize = canvasMaxSize,
                                        onReturnToCrop = onReturnToCrop,
                                        onBrushModeChanged = onBrushModeChanged,
                                        onBrushRadiusChanged = onBrushRadiusChanged,
                                        onToggleCheckerboard = onToggleCheckerboard,
                                        onUndoStroke = onUndoStroke,
                                        onReRun = {
                                            onBrushModeChanged(MascotBrushMode.NONE)
                                            onGeneratePreview()
                                        },
                                        onStrokeStart = onStrokeStart,
                                        onStrokeSegment = onStrokeSegment,
                                        onStrokeEnd = onStrokeEnd,
                                        onInteractionActive = { isCanvasInteracting = it }
                                    )

                                    CreatorPersonalizationSection(
                                        selectedStyle = creatorState.style,
                                        stickerOutlineEnabled = creatorState.stickerOutlineEnabled,
                                        isProcessing = creatorState.isProcessing,
                                        selectedRelationship = selectedRelationship,
                                        nameText = nameText,
                                        selectedTone = selectedTone,
                                        customMessages = customMessages,
                                        onSelectStyle = onStyleSelected,
                                        onStickerOutlineChanged = onStickerOutlineChanged,
                                        onRelationshipSelected = { rel ->
                                            val prevDefault = selectedRelationship.defaultName
                                            selectedRelationship = rel
                                            selectedTone = rel.defaultTone
                                            if (nameText.isBlank() || nameText == prevDefault) {
                                                nameText = rel.defaultName
                                            }
                                        },
                                        onNameChanged = { nameText = it },
                                        onToneSelected = { selectedTone = it },
                                        onCustomMessagesChanged = { customMessages = it },
                                        onSave = {
                                            haptic.success()
                                            onSaveMascot(nameText, selectedRelationship, selectedTone, customMessages)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CreatorPhotoPickerAndTip(
    hasSource: Boolean,
    modelState: MascotModelsDownloadState,
    errorMessage: String?,
    onPickPhoto: () -> Unit,
    onDownloadModels: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (modelState !is MascotModelsDownloadState.Ready) {
            OnnxModelsBanner(
                state = modelState,
                onDownloadClick = onDownloadModels
            )
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .size(18.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Pick a clean photo",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Use a single portrait (one person or pet) with a clear, plain background for the sharpest cutout.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        OutlinedButton(
            onClick = onPickPhoto,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 46.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (hasSource) "Change Photo" else "Choose Single-Portrait Photo",
                style = MaterialTheme.typography.labelLarge
            )
        }

        if (errorMessage != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
}

@Composable
private fun CropStageSection(
    sourceBitmap: Bitmap,
    creatorState: MascotCreatorUiState,
    canvasMaxSize: Dp,
    onCropChanged: (Float, Float, Float) -> Unit,
    onInteractionActive: (Boolean) -> Unit,
    onGeneratePreview: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "1. Frame Subject",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
        )
        Text(
            text = "Drag or pinch inside the circle to center the face or pet.",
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
                onInteractionActive = onInteractionActive,
                modifier = Modifier.size(canvasMaxSize)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Zoom",
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.width(44.dp)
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

        Button(
            onClick = onGeneratePreview,
            enabled = !creatorState.isProcessing,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            if (creatorState.isProcessing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(creatorState.statusMessage ?: "Processing...")
            } else {
                Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (creatorState.style == MascotCartoonStyle.STICKER_ORIGINAL) {
                        "Remove Background"
                    } else {
                        "Cartoonize & Cut Out"
                    },
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun CutoutAndBrushStageSection(
    creatorState: MascotCreatorUiState,
    canvasMaxSize: Dp,
    onReturnToCrop: () -> Unit,
    onBrushModeChanged: (MascotBrushMode) -> Unit,
    onBrushRadiusChanged: (Float) -> Unit,
    onToggleCheckerboard: () -> Unit,
    onUndoStroke: () -> Unit,
    onReRun: () -> Unit,
    onStrokeStart: () -> Unit,
    onStrokeSegment: (Float, Float, Float, Float) -> Unit,
    onStrokeEnd: () -> Unit,
    onInteractionActive: (Boolean) -> Unit
) {
    val processed = creatorState.processedResult ?: return
    val displayBitmap = creatorState.liveBrushPreviewBitmap ?: processed.fullBitmap

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "2. Clean Cutout",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = onToggleCheckerboard,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.heightIn(min = 44.dp)
                ) {
                    Icon(Icons.Rounded.Contrast, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (creatorState.darkCheckerboard) "Light Grid" else "Dark Grid",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                OutlinedButton(
                    onClick = onReturnToCrop,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.heightIn(min = 44.dp)
                ) {
                    Text("Re-crop", style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            TransparentResultCanvas(
                bitmap = displayBitmap,
                brushMode = creatorState.brushMode,
                brushRadiusNorm = creatorState.brushRadiusNorm,
                darkCheckerboard = creatorState.darkCheckerboard,
                isProcessing = creatorState.isProcessing,
                statusMessage = creatorState.statusMessage,
                onStrokeStart = onStrokeStart,
                onStrokeSegment = onStrokeSegment,
                onStrokeEnd = onStrokeEnd,
                onInteractionActive = onInteractionActive,
                modifier = Modifier.size(canvasMaxSize)
            )
        }

        if (processed.lowConfidenceWarning) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Busy background detected. Tap Erase BG and drag around leftover edges, or try a photo with a plain background.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }
        }

        // Primary touch-up toolbar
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
                leadingIcon = { Icon(Icons.Rounded.Visibility, null, Modifier.size(15.dp)) },
                label = { Text("Preview") },
                modifier = Modifier.heightIn(min = 44.dp)
            )
            FilterChip(
                selected = creatorState.brushMode == MascotBrushMode.ERASE,
                onClick = { onBrushModeChanged(MascotBrushMode.ERASE) },
                leadingIcon = { Icon(Icons.Rounded.Brush, null, Modifier.size(15.dp)) },
                label = { Text("Erase BG") },
                modifier = Modifier.heightIn(min = 44.dp)
            )
            FilterChip(
                selected = creatorState.brushMode == MascotBrushMode.RESTORE,
                onClick = { onBrushModeChanged(MascotBrushMode.RESTORE) },
                leadingIcon = { Icon(Icons.Rounded.Brush, null, Modifier.size(15.dp)) },
                label = { Text("Restore") },
                modifier = Modifier.heightIn(min = 44.dp)
            )
            OutlinedButton(
                onClick = onUndoStroke,
                enabled = creatorState.canUndoMask,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.heightIn(min = 44.dp)
            ) {
                Icon(Icons.AutoMirrored.Rounded.Undo, null, Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Undo", style = MaterialTheme.typography.labelSmall)
            }
            OutlinedButton(
                onClick = onReRun,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.heightIn(min = 44.dp)
            ) {
                Icon(Icons.Rounded.Refresh, null, Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Reset", style = MaterialTheme.typography.labelSmall)
            }
        }

        // Adjustable Brush Size Slider + S / M / L Presets whenever Erase or Restore is active
        if (creatorState.brushMode != MascotBrushMode.NONE) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Brush Size",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            val dotSizeDp = (8f + ((creatorState.brushRadiusNorm - 0.02f) / 0.11f) * 18f).dp
                            Box(
                                modifier = Modifier
                                    .size(28.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(dotSizeDp)
                                        .background(
                                            color = if (creatorState.brushMode == MascotBrushMode.ERASE) {
                                                MaterialTheme.colorScheme.error.copy(alpha = 0.75f)
                                            } else {
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
                                            },
                                            shape = CircleShape
                                        )
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            BrushSizePresetChip("S", 0.028f, creatorState.brushRadiusNorm, onBrushRadiusChanged)
                            BrushSizePresetChip("M", 0.055f, creatorState.brushRadiusNorm, onBrushRadiusChanged)
                            BrushSizePresetChip("L", 0.105f, creatorState.brushRadiusNorm, onBrushRadiusChanged)
                        }
                    }

                    Slider(
                        value = creatorState.brushRadiusNorm,
                        onValueChange = onBrushRadiusChanged,
                        valueRange = 0.02f..0.13f,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        text = if (creatorState.brushMode == MascotBrushMode.ERASE) {
                            "Drag over leftover background spots to erase them cleanly."
                        } else {
                            "Drag over edges you want to bring back."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun BrushSizePresetChip(
    label: String,
    presetRadius: Float,
    currentRadius: Float,
    onSelect: (Float) -> Unit
) {
    val selected = kotlin.math.abs(currentRadius - presetRadius) < 0.012f
    FilterChip(
        selected = selected,
        onClick = { onSelect(presetRadius) },
        label = { Text(label, fontWeight = FontWeight.SemiBold) },
        modifier = Modifier.heightIn(min = 40.dp)
    )
}

@Composable
private fun CreatorPersonalizationSection(
    selectedStyle: MascotCartoonStyle,
    stickerOutlineEnabled: Boolean,
    isProcessing: Boolean,
    selectedRelationship: MascotRelationship,
    nameText: String,
    selectedTone: MascotTone,
    customMessages: List<String>,
    onSelectStyle: (MascotCartoonStyle) -> Unit,
    onStickerOutlineChanged: (Boolean) -> Unit,
    onRelationshipSelected: (MascotRelationship) -> Unit,
    onNameChanged: (String) -> Unit,
    onToneSelected: (MascotTone) -> Unit,
    onCustomMessagesChanged: (List<String>) -> Unit,
    onSave: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StyleSelectorRow(
            selectedStyle = selectedStyle,
            onSelectStyle = onSelectStyle
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Sticker Border",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                Text(
                    text = "Clean white outline around the cutout",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = stickerOutlineEnabled,
                onCheckedChange = onStickerOutlineChanged
            )
        }

        Text(
            text = "3. Buddy Details",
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
                    onClick = { onRelationshipSelected(rel) },
                    label = { Text(rel.label) },
                    modifier = Modifier.heightIn(min = 44.dp)
                )
            }
        }

        OutlinedTextField(
            value = nameText,
            onValueChange = onNameChanged,
            label = { Text("Buddy Name (e.g. Mom, Bruno, Coach)") },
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
                    onClick = { onToneSelected(tone) },
                    label = { Text(tone.label) },
                    modifier = Modifier.heightIn(min = 44.dp)
                )
            }
        }

        MascotBubbleMessageEditor(
            mascotName = nameText,
            relationship = selectedRelationship,
            tone = selectedTone,
            customMessages = customMessages,
            onCustomMessagesChanged = onCustomMessagesChanged
        )

        Button(
            onClick = onSave,
            enabled = !isProcessing,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Set as Active Buddy", fontWeight = FontWeight.Bold)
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
                text = "One-time download for on-device background removal and cartoon style.",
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
                    Button(
                        onClick = onDownloadClick,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) {
                        Icon(Icons.Rounded.Download, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Retry Download")
                    }
                }
                else -> {
                    Button(
                        onClick = onDownloadClick,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) {
                        Icon(Icons.Rounded.Download, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Download Offline Models")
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
                    label = { Text(style.label) },
                    modifier = Modifier.heightIn(min = 44.dp)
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
    brushRadiusNorm: Float,
    darkCheckerboard: Boolean,
    isProcessing: Boolean,
    statusMessage: String?,
    onStrokeStart: () -> Unit,
    onStrokeSegment: (fromX: Float, fromY: Float, toX: Float, toY: Float) -> Unit,
    onStrokeEnd: () -> Unit,
    onInteractionActive: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val imgBitmap = remember(bitmap) { bitmap.asImageBitmap() }
    val latestOnStart by rememberUpdatedState(onStrokeStart)
    val latestOnSegment by rememberUpdatedState(onStrokeSegment)
    val latestOnEnd by rememberUpdatedState(onStrokeEnd)
    val latestOnInteraction by rememberUpdatedState(onInteractionActive)

    var activeBrushNorm by remember { mutableStateOf<Offset?>(null) }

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
                            latestOnStart()
                            var prevNx = (down.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            var prevNy = (down.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                            activeBrushNorm = Offset(prevNx, prevNy)
                            latestOnSegment(prevNx, prevNy, prevNx, prevNy)

                            try {
                                do {
                                    val event = awaitPointerEvent()
                                    event.changes.forEach { change ->
                                        if (change.pressed && change.positionChanged()) {
                                            val nx = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                            val ny = (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                            activeBrushNorm = Offset(nx, ny)
                                            latestOnSegment(prevNx, prevNy, nx, ny)
                                            prevNx = nx
                                            prevNy = ny
                                            change.consume()
                                        }
                                    }
                                } while (event.changes.any { it.pressed })
                            } finally {
                                activeBrushNorm = null
                                latestOnEnd()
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
            val cell = 16.dp.toPx()
            val cols = (size.width / cell).toInt() + 1
            val rows = (size.height / cell).toInt() + 1
            val light = if (darkCheckerboard) Color(0xFF1F242D) else Color(0xFFE5E7EB)
            val dark = if (darkCheckerboard) Color(0xFF2B313D) else Color(0xFFD1D5DB)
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

        // Live brush ring overlay at the active touch position
        val pointerNorm = activeBrushNorm
        if (pointerNorm != null && brushMode != MascotBrushMode.NONE) {
            val ringColor = if (brushMode == MascotBrushMode.ERASE) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.primary
            }
            Canvas(modifier = Modifier.fillMaxSize()) {
                val centerPx = Offset(pointerNorm.x * size.width, pointerNorm.y * size.height)
                val radiusPx = brushRadiusNorm * size.minDimension
                drawCircle(
                    color = ringColor.copy(alpha = 0.22f),
                    radius = radiusPx,
                    center = centerPx
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.90f),
                    radius = radiusPx + 1.5.dp.toPx(),
                    center = centerPx,
                    style = Stroke(width = 1.5.dp.toPx())
                )
                drawCircle(
                    color = ringColor,
                    radius = radiusPx,
                    center = centerPx,
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }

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

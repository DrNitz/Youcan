package com.drnitz.youcan.ui.mascot

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.drnitz.youcan.core.ai.MascotModelManager
import com.drnitz.youcan.core.ai.MascotModelsDownloadState
import com.drnitz.youcan.core.ai.MascotProcessedResult
import com.drnitz.youcan.core.ai.OnnxMascotProcessor
import com.drnitz.youcan.data.preferences.AppPreferences
import com.drnitz.youcan.data.repository.MascotRepository
import com.drnitz.youcan.domain.model.MascotCartoonStyle
import com.drnitz.youcan.domain.model.MascotItem
import com.drnitz.youcan.domain.model.MascotMaskBrush
import com.drnitz.youcan.domain.model.MascotRelationship
import com.drnitz.youcan.domain.model.MascotTone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Immutable
data class MascotCreatorUiState(
    val sourceBitmap: Bitmap? = null,
    val croppedSquare512: Bitmap? = null,
    val stylized512: Bitmap? = null,
    val processedResult: MascotProcessedResult? = null,
    val liveBrushPreviewBitmap: Bitmap? = null,
    val cropCenterX: Float = 0.5f,
    val cropCenterY: Float = 0.45f,
    val cropZoom: Float = 1.0f,
    val style: MascotCartoonStyle = MascotCartoonStyle.CLASSIC_CARTOON,
    val stickerOutlineEnabled: Boolean = true,
    val isProcessing: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val brushMode: MascotBrushMode = MascotBrushMode.NONE,
    val brushRadiusNorm: Float = 0.055f,
    val canUndoMask: Boolean = false,
    val darkCheckerboard: Boolean = false
)

enum class MascotBrushMode { NONE, ERASE, RESTORE }

class MascotViewModel(
    context: Context,
    private val mascotRepository: MascotRepository,
    val modelManager: MascotModelManager,
    private val preferences: AppPreferences
) : ViewModel() {

    private val processor = OnnxMascotProcessor(context.applicationContext, modelManager)

    val mascots: StateFlow<List<MascotItem>> = mascotRepository.observeAllMascots()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = listOf(MascotRepository.defaultPrebuiltMascot())
        )

    val activeMascot: StateFlow<MascotItem> = mascotRepository.observeActiveMascot()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = MascotRepository.defaultPrebuiltMascot()
        )

    val modelDownloadState: StateFlow<MascotModelsDownloadState> = modelManager.state

    private val _creatorState = MutableStateFlow(MascotCreatorUiState())
    val creatorState: StateFlow<MascotCreatorUiState> = _creatorState.asStateFlow()

    // Cached editable alpha mask (512x512) and bounded undo history for crisp touch-ups
    private var workingAlphaMask: FloatArray? = null
    private val maskUndoHistory = ArrayDeque<FloatArray>()
    private val brushMutex = Mutex()

    init {
        viewModelScope.launch {
            mascotRepository.ensurePrebuiltSeeded()
        }
    }

    fun selectMascot(id: Long) {
        viewModelScope.launch {
            mascotRepository.selectMascot(id)
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            preferences.setMascotOnboardingCompleted(true)
        }
    }

    fun downloadCoreModels(onReady: (() -> Unit)? = null) {
        modelManager.startCoreDownload(onReady)
    }

    fun deleteDownloadedModels() {
        modelManager.deleteAllModels()
    }

    fun updateMascotMetadata(
        id: Long,
        name: String,
        relationship: MascotRelationship,
        tone: MascotTone,
        customMessages: List<String>
    ) {
        viewModelScope.launch {
            mascotRepository.updateMascotMetadata(id, name, relationship, tone, customMessages)
        }
    }

    fun deleteMascot(id: Long) {
        viewModelScope.launch {
            mascotRepository.deleteMascot(id)
        }
    }

    fun loadSourcePhoto(uri: Uri) {
        viewModelScope.launch {
            _creatorState.update { it.copy(isProcessing = true, errorMessage = null, statusMessage = "Loading photo...") }
            val res = processor.loadOrientedBitmap(uri)
            res.onSuccess { bmp ->
                workingAlphaMask = null
                _creatorState.update {
                    it.copy(
                        sourceBitmap = bmp,
                        croppedSquare512 = null,
                        stylized512 = null,
                        processedResult = null,
                        cropCenterX = 0.5f,
                        cropCenterY = 0.45f,
                        cropZoom = 1f,
                        isProcessing = false,
                        statusMessage = null,
                        errorMessage = null,
                        brushMode = MascotBrushMode.NONE
                    )
                }
            }.onFailure { err ->
                _creatorState.update {
                    it.copy(
                        isProcessing = false,
                        statusMessage = null,
                        errorMessage = err.message ?: "Unable to read photo."
                    )
                }
            }
        }
    }

    fun updateCrop(centerX: Float, centerY: Float, zoom: Float) {
        _creatorState.update {
            it.copy(
                cropCenterX = centerX.coerceIn(0f, 1f),
                cropCenterY = centerY.coerceIn(0f, 1f),
                cropZoom = zoom.coerceIn(1f, 3.5f)
            )
        }
    }

    fun setStyle(style: MascotCartoonStyle) {
        val current = _creatorState.value
        if (current.style == style && current.stylized512 != null) return
        _creatorState.update { it.copy(style = style, errorMessage = null) }
        if (current.croppedSquare512 != null) {
            restyleCurrentCrop(style)
        }
    }

    fun setStickerOutline(enabled: Boolean) {
        val current = _creatorState.value
        _creatorState.update { it.copy(stickerOutlineEnabled = enabled) }
        val stylized = current.stylized512 ?: return
        viewModelScope.launch {
            brushMutex.withLock {
                val mask = workingAlphaMask ?: return@withLock
                _creatorState.update { it.copy(isProcessing = true) }
                val result = processor.composeFinalMascot(stylized, mask, enabled, preservePlacement = true)
                _creatorState.update {
                    it.copy(processedResult = result, liveBrushPreviewBitmap = null, isProcessing = false)
                }
            }
        }
    }

    fun setBrushMode(mode: MascotBrushMode) {
        _creatorState.update { it.copy(brushMode = mode) }
    }

    fun setBrushRadius(radiusNorm: Float) {
        _creatorState.update { it.copy(brushRadiusNorm = radiusNorm.coerceIn(0.02f, 0.13f)) }
    }

    fun toggleCheckerboardBackdrop() {
        _creatorState.update { it.copy(darkCheckerboard = !it.darkCheckerboard) }
    }

    fun returnToCrop() {
        workingAlphaMask = null
        maskUndoHistory.clear()
        _creatorState.update {
            it.copy(
                croppedSquare512 = null,
                stylized512 = null,
                processedResult = null,
                liveBrushPreviewBitmap = null,
                brushMode = MascotBrushMode.NONE,
                canUndoMask = false,
                errorMessage = null
            )
        }
    }

    /**
     * Generates the 512×512 canonical crop, removes background via ONNX U2-NetP,
     * normalizes subject placement once, and applies the selected cartoon style.
     */
    fun generatePreview() {
        val state = _creatorState.value
        val source = state.sourceBitmap ?: return

        viewModelScope.launch {
            try {
                _creatorState.update {
                    it.copy(isProcessing = true, errorMessage = null, statusMessage = "Framing 1:1 square...")
                }

                val square = withContext(Dispatchers.Default) {
                    processor.cropToCanonicalSquare(
                        source = source,
                        centerXNorm = state.cropCenterX,
                        centerYNorm = state.cropCenterY,
                        zoom = state.cropZoom
                    )
                }

                if (!modelManager.isSegmentationReady()) {
                    _creatorState.update {
                        it.copy(
                            isProcessing = false,
                            croppedSquare512 = square,
                            statusMessage = null,
                            errorMessage = "Download the offline ONNX AI pack (~10 MB) first for accurate background removal."
                        )
                    }
                    return@launch
                }

                if (state.style == MascotCartoonStyle.ANIME_PORTRAIT && !modelManager.isAnimeReady()) {
                    _creatorState.update { it.copy(statusMessage = "Downloading Anime Portrait ONNX model (~8 MB)...") }
                    modelManager.ensureAnimeModelReady()
                }

                _creatorState.update { it.copy(statusMessage = "Removing background with ONNX...") }
                val rawAlphaMask = processor.extractForegroundAlphaMask(square)
                val (normSquare, normMask) = processor.normalizeSubjectToCanonical(square, rawAlphaMask)
                workingAlphaMask = normMask
                maskUndoHistory.clear()

                _creatorState.update { it.copy(statusMessage = "Applying ${state.style.label} style...") }
                val stylized = processor.stylizeCartoon(normSquare, state.style)

                _creatorState.update { it.copy(statusMessage = "Finalizing transparent PNG...") }
                val composed = processor.composeFinalMascot(
                    stylized,
                    normMask,
                    state.stickerOutlineEnabled,
                    preservePlacement = true
                )

                _creatorState.update {
                    it.copy(
                        croppedSquare512 = normSquare,
                        stylized512 = stylized,
                        processedResult = composed,
                        liveBrushPreviewBitmap = null,
                        canUndoMask = false,
                        isProcessing = false,
                        statusMessage = null,
                        errorMessage = null
                    )
                }
            } catch (e: Exception) {
                _creatorState.update {
                    it.copy(
                        isProcessing = false,
                        statusMessage = null,
                        errorMessage = e.message ?: "Failed to process image."
                    )
                }
            }
        }
    }

    private fun restyleCurrentCrop(style: MascotCartoonStyle) {
        val square = _creatorState.value.croppedSquare512 ?: return
        val outline = _creatorState.value.stickerOutlineEnabled

        viewModelScope.launch {
            try {
                brushMutex.withLock {
                    val mask = workingAlphaMask ?: return@withLock
                    _creatorState.update {
                        it.copy(isProcessing = true, errorMessage = null, statusMessage = "Applying ${style.label}...")
                    }
                    if (style == MascotCartoonStyle.ANIME_PORTRAIT && !modelManager.isAnimeReady()) {
                        _creatorState.update { it.copy(statusMessage = "Downloading Anime Portrait ONNX model...") }
                        val ok = modelManager.ensureAnimeModelReady()
                        if (!ok) {
                            _creatorState.update {
                                it.copy(
                                    isProcessing = false,
                                    statusMessage = null,
                                    errorMessage = "Unable to download Anime Portrait model."
                                )
                            }
                            return@withLock
                        }
                    }
                    if (style == MascotCartoonStyle.CLASSIC_CARTOON && !modelManager.isCartoonizerReady()) {
                        _creatorState.update {
                            it.copy(
                                isProcessing = false,
                                statusMessage = null,
                                errorMessage = "Download the offline ONNX AI pack first."
                            )
                        }
                        return@withLock
                    }
                    val stylized = processor.stylizeCartoon(square, style)
                    val composed = processor.composeFinalMascot(stylized, mask, outline, preservePlacement = true)
                    _creatorState.update {
                        it.copy(
                            stylized512 = stylized,
                            processedResult = composed,
                            liveBrushPreviewBitmap = null,
                            isProcessing = false,
                            statusMessage = null
                        )
                    }
                }
            } catch (e: Exception) {
                _creatorState.update {
                    it.copy(
                        isProcessing = false,
                        statusMessage = null,
                        errorMessage = e.message ?: "Could not apply style."
                    )
                }
            }
        }
    }

    fun beginMaskStroke() {
        val mode = _creatorState.value.brushMode
        if (mode == MascotBrushMode.NONE) return
        viewModelScope.launch {
            brushMutex.withLock {
                val mask = workingAlphaMask ?: return@withLock
                if (maskUndoHistory.size >= 12) {
                    maskUndoHistory.removeFirst()
                }
                maskUndoHistory.addLast(mask.copyOf())
                _creatorState.update { it.copy(canUndoMask = true) }
            }
        }
    }

    fun applyMaskBrushSegment(fromNormX: Float, fromNormY: Float, toNormX: Float, toNormY: Float) {
        val state = _creatorState.value
        val mode = state.brushMode
        if (mode == MascotBrushMode.NONE) return
        val stylized = state.stylized512 ?: return
        val radius = state.brushRadiusNorm

        viewModelScope.launch {
            brushMutex.withLock {
                val mask = workingAlphaMask ?: return@withLock
                withContext(Dispatchers.Default) {
                    MascotMaskBrush.applySegment(
                        mask = mask,
                        size = OnnxMascotProcessor.CANONICAL_SIZE,
                        fromNormX = fromNormX,
                        fromNormY = fromNormY,
                        toNormX = toNormX,
                        toNormY = toNormY,
                        radiusNorm = radius,
                        erase = (mode == MascotBrushMode.ERASE)
                    )
                }
                val fastBitmap = processor.composeFastBrushPreview(stylized, mask)
                _creatorState.update { it.copy(liveBrushPreviewBitmap = fastBitmap) }
            }
        }
    }

    fun commitMaskStroke() {
        val state = _creatorState.value
        val stylized = state.stylized512 ?: return
        val outline = state.stickerOutlineEnabled
        viewModelScope.launch {
            brushMutex.withLock {
                val mask = workingAlphaMask ?: return@withLock
                val composed = processor.composeFinalMascot(stylized, mask, outline, preservePlacement = true)
                _creatorState.update { it.copy(processedResult = composed, liveBrushPreviewBitmap = null) }
            }
        }
    }

    fun undoLastMaskStroke() {
        val state = _creatorState.value
        val stylized = state.stylized512 ?: return
        val outline = state.stickerOutlineEnabled
        viewModelScope.launch {
            brushMutex.withLock {
                val previous = maskUndoHistory.removeLastOrNull() ?: return@withLock
                workingAlphaMask = previous
                val composed = processor.composeFinalMascot(stylized, previous, outline, preservePlacement = true)
                _creatorState.update {
                    it.copy(
                        processedResult = composed,
                        liveBrushPreviewBitmap = null,
                        canUndoMask = maskUndoHistory.isNotEmpty()
                    )
                }
            }
        }
    }

    fun saveCreatedMascot(
        name: String,
        relationship: MascotRelationship,
        tone: MascotTone,
        customMessages: List<String>,
        onSaved: (MascotItem) -> Unit
    ) {
        val state = _creatorState.value
        val result = state.processedResult ?: return

        viewModelScope.launch {
            _creatorState.update { it.copy(isProcessing = true, statusMessage = "Saving mascot...") }
            val created = mascotRepository.createCustomMascot(
                name = name,
                relationship = relationship,
                tone = tone,
                customMessages = customMessages,
                fullBitmap = result.fullBitmap,
                thumbBitmap = result.thumbBitmap,
                stickerOutlineEnabled = state.stickerOutlineEnabled
            )
            preferences.setMascotOnboardingCompleted(true)
            resetCreator()
            onSaved(created)
        }
    }

    fun resetCreator() {
        workingAlphaMask = null
        maskUndoHistory.clear()
        _creatorState.value = MascotCreatorUiState()
    }
}

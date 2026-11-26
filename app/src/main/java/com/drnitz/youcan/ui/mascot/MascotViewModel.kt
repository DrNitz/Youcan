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
    val cropCenterX: Float = 0.5f,
    val cropCenterY: Float = 0.45f,
    val cropZoom: Float = 1.0f,
    val style: MascotCartoonStyle = MascotCartoonStyle.CLASSIC_CARTOON,
    val stickerOutlineEnabled: Boolean = true,
    val isProcessing: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val brushMode: MascotBrushMode = MascotBrushMode.NONE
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

    // Cached editable alpha mask (512x512) for fast brush touch-ups without re-running ONNX
    private var workingAlphaMask: FloatArray? = null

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
        customLine: String
    ) {
        viewModelScope.launch {
            mascotRepository.updateMascotMetadata(id, name, relationship, tone, customLine)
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
        val mask = workingAlphaMask ?: return
        viewModelScope.launch {
            _creatorState.update { it.copy(isProcessing = true) }
            val result = processor.composeFinalMascot(stylized, mask, enabled)
            _creatorState.update { it.copy(processedResult = result, isProcessing = false) }
        }
    }

    fun setBrushMode(mode: MascotBrushMode) {
        _creatorState.update { it.copy(brushMode = mode) }
    }

    fun returnToCrop() {
        workingAlphaMask = null
        _creatorState.update {
            it.copy(
                croppedSquare512 = null,
                stylized512 = null,
                processedResult = null,
                brushMode = MascotBrushMode.NONE,
                errorMessage = null
            )
        }
    }

    /**
     * Generates the 512×512 canonical crop, removes background via ONNX U2-NetP,
     * and applies the selected cartoon style.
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
                val alphaMask = processor.extractForegroundAlphaMask(square)
                workingAlphaMask = alphaMask

                _creatorState.update { it.copy(statusMessage = "Applying ${state.style.label} style...") }
                val stylized = processor.stylizeCartoon(square, state.style)

                _creatorState.update { it.copy(statusMessage = "Finalizing transparent PNG...") }
                val composed = processor.composeFinalMascot(stylized, alphaMask, state.stickerOutlineEnabled)

                _creatorState.update {
                    it.copy(
                        croppedSquare512 = square,
                        stylized512 = stylized,
                        processedResult = composed,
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
        val mask = workingAlphaMask ?: return
        val outline = _creatorState.value.stickerOutlineEnabled

        viewModelScope.launch {
            try {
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
                        return@launch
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
                    return@launch
                }
                val stylized = processor.stylizeCartoon(square, style)
                val composed = processor.composeFinalMascot(stylized, mask, outline)
                _creatorState.update {
                    it.copy(
                        stylized512 = stylized,
                        processedResult = composed,
                        isProcessing = false,
                        statusMessage = null
                    )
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

    /**
     * Applies a soft circular erase/restore touch-up directly to the 512×512 alpha mask.
     */
    fun applyMaskBrushStroke(normX: Float, normY: Float, radiusNorm: Float = 0.055f) {
        val mode = _creatorState.value.brushMode
        if (mode == MascotBrushMode.NONE) return
        val mask = workingAlphaMask ?: return
        val stylized = _creatorState.value.stylized512 ?: return
        val outline = _creatorState.value.stickerOutlineEnabled

        viewModelScope.launch {
            val n = OnnxMascotProcessor.CANONICAL_SIZE
            val cx = (normX.coerceIn(0f, 1f) * n)
            val cy = (normY.coerceIn(0f, 1f) * n)
            val r = (radiusNorm * n).coerceAtLeast(6f)
            val targetVal = if (mode == MascotBrushMode.ERASE) 0f else 1f

            withContext(Dispatchers.Default) {
                val x0 = max(0, (cx - r).roundToInt())
                val x1 = min(n - 1, (cx + r).roundToInt())
                val y0 = max(0, (cy - r).roundToInt())
                val y1 = min(n - 1, (cy + r).roundToInt())
                for (y in y0..y1) {
                    val dy = y - cy
                    for (x in x0..x1) {
                        val dist = hypot((x - cx).toDouble(), dy.toDouble()).toFloat()
                        if (dist <= r) {
                            val falloff = 1f - (dist / r)
                            val idx = y * n + x
                            mask[idx] = (mask[idx] + (targetVal - mask[idx]) * (falloff * 0.85f).coerceIn(0f, 1f))
                                .coerceIn(0f, 1f)
                        }
                    }
                }
            }
            val composed = processor.composeFinalMascot(stylized, mask, outline)
            _creatorState.update { it.copy(processedResult = composed) }
        }
    }

    fun saveCreatedMascot(
        name: String,
        relationship: MascotRelationship,
        tone: MascotTone,
        customLine: String,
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
                customLine = customLine,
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
        _creatorState.value = MascotCreatorUiState()
    }
}

package com.drnitz.youcan.core.ai

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.media.ExifInterface
import android.net.Uri
import android.util.Log
import com.drnitz.youcan.domain.model.MascotCartoonStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.FloatBuffer
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class MascotProcessedResult(
    val fullBitmap: Bitmap,
    val thumbBitmap: Bitmap,
    val foregroundCoverage: Float,
    val lowConfidenceWarning: Boolean
)

/**
 * Pure on-device ONNX Runtime + Bitmap pipeline for creating standardized,
 * transparent-background cartoon mascots from user photos.
 */
class OnnxMascotProcessor(
    private val context: Context,
    private val modelManager: MascotModelManager
) {
    companion object {
        private const val TAG = "YoucanOnnxMascot"
        const val CANONICAL_SIZE = 512
        const val THUMB_SIZE = 128
        const val MIN_SOURCE_DIM = 160
        private const val U2NET_SIZE = 320
        private const val OUTLINE_RADIUS_PX = 9

        private val IMAGENET_MEAN = floatArrayOf(0.485f, 0.456f, 0.406f)
        private val IMAGENET_STD = floatArrayOf(0.229f, 0.224f, 0.225f)
    }

    private val ortEnv: OrtEnvironment by lazy { OrtEnvironment.getEnvironment() }

    /**
     * Decodes a gallery/camera URI with EXIF orientation correction and memory-safe downsampling,
     * rejecting images below [MIN_SOURCE_DIM] pixels.
     */
    suspend fun loadOrientedBitmap(uri: Uri): Result<Bitmap> = withContext(Dispatchers.IO) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            val boundsStream = context.contentResolver.openInputStream(uri)
                ?: throw IllegalArgumentException("Could not open selected photo.")
            boundsStream.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }

            val rawW = bounds.outWidth
            val rawH = bounds.outHeight
            if (rawW <= 0 || rawH <= 0) {
                throw IllegalArgumentException("Selected file is not a valid image.")
            }
            if (min(rawW, rawH) < MIN_SOURCE_DIM) {
                throw IllegalArgumentException(
                    "Photo is too small (${rawW}×${rawH}). Please choose one at least ${MIN_SOURCE_DIM}×${MIN_SOURCE_DIM} px."
                )
            }

            var sampleSize = 1
            while (max(rawW / sampleSize, rawH / sampleSize) > 1280) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decodeStream = context.contentResolver.openInputStream(uri)
                ?: throw IllegalArgumentException("Could not open selected photo.")
            val decoded = decodeStream.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: throw IllegalArgumentException("Unable to decode image.")

            val orientation = runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                }
            }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

            applyExifOrientation(decoded, orientation)
        }
    }

    /**
     * Enforces a strict 1:1 square measurement around [centerXNorm]/[centerYNorm] at [zoom]
     * and scales the cropped region to [CANONICAL_SIZE]×[CANONICAL_SIZE].
     */
    fun cropToCanonicalSquare(
        source: Bitmap,
        centerXNorm: Float = 0.5f,
        centerYNorm: Float = 0.5f,
        zoom: Float = 1f
    ): Bitmap {
        val w = source.width
        val h = source.height
        val clampedZoom = zoom.coerceIn(1f, 3.5f)
        val baseSide = min(w, h).toFloat()
        val cropSide = (baseSide / clampedZoom).roundToInt().coerceIn(64, min(w, h))

        val half = cropSide / 2f
        val cx = (centerXNorm.coerceIn(0f, 1f) * w).coerceIn(half, w - half)
        val cy = (centerYNorm.coerceIn(0f, 1f) * h).coerceIn(half, h - half)

        val left = (cx - half).roundToInt().coerceIn(0, w - cropSide)
        val top = (cy - half).roundToInt().coerceIn(0, h - cropSide)

        val out = Bitmap.createBitmap(CANONICAL_SIZE, CANONICAL_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(
            source,
            Rect(left, top, left + cropSide, top + cropSide),
            Rect(0, 0, CANONICAL_SIZE, CANONICAL_SIZE),
            paint
        )
        return out
    }

    /**
     * Extracts a smooth 512×512 normalized foreground alpha mask (`0f..1f`).
     * Preserves existing transparency if the imported image is already a transparent PNG;
     * otherwise runs on-device U2-NetP segmentation (`[1, 3, 320, 320]`).
     */
    suspend fun extractForegroundAlphaMask(square512: Bitmap): FloatArray = withContext(Dispatchers.Default) {
        val existingPixels = IntArray(CANONICAL_SIZE * CANONICAL_SIZE)
        square512.getPixels(existingPixels, 0, CANONICAL_SIZE, 0, 0, CANONICAL_SIZE, CANONICAL_SIZE)
        var transparentCount = 0
        for (px in existingPixels) {
            if (((px ushr 24) and 0xFF) < 245) transparentCount++
        }
        if (transparentCount >= (existingPixels.size * 0.08f).toInt()) {
            return@withContext FloatArray(existingPixels.size) { i ->
                ((existingPixels[i] ushr 24) and 0xFF) / 255f
            }
        }

        val modelFile = modelManager.segmentationModelFile
        if (!modelManager.isSegmentationReady()) {
            throw IllegalStateException("Background remover model is not downloaded yet.")
        }

        val input320 = Bitmap.createScaledBitmap(square512, U2NET_SIZE, U2NET_SIZE, true)
        val pixels = IntArray(U2NET_SIZE * U2NET_SIZE)
        input320.getPixels(pixels, 0, U2NET_SIZE, 0, 0, U2NET_SIZE, U2NET_SIZE)
        if (input320 !== square512) input320.recycle()

        val planeSize = U2NET_SIZE * U2NET_SIZE
        val inputBuffer = FloatBuffer.allocate(3 * planeSize)
        val arr = inputBuffer.array()
        for (i in 0 until planeSize) {
            val px = pixels[i]
            val r = ((px shr 16) and 0xFF) / 255f
            val g = ((px shr 8) and 0xFF) / 255f
            val b = (px and 0xFF) / 255f
            arr[i] = (r - IMAGENET_MEAN[0]) / IMAGENET_STD[0]
            arr[planeSize + i] = (g - IMAGENET_MEAN[1]) / IMAGENET_STD[1]
            arr[2 * planeSize + i] = (b - IMAGENET_MEAN[2]) / IMAGENET_STD[2]
        }

        val rawMask320 = createOrtSession(modelFile).use { session ->
            val inputName = session.inputNames.first()
            OnnxTensor.createTensor(
                ortEnv,
                inputBuffer,
                longArrayOf(1L, 3L, U2NET_SIZE.toLong(), U2NET_SIZE.toLong())
            ).use { tensor ->
                session.run(mapOf(inputName to tensor)).use { results ->
                    val outTensor = results[0] as OnnxTensor
                    val outBuf = outTensor.floatBuffer
                    val outArr = FloatArray(planeSize)
                    outBuf.get(outArr, 0, min(planeSize, outBuf.remaining()))
                    outArr
                }
            }
        }

        var minVal = Float.MAX_VALUE
        var maxVal = -Float.MAX_VALUE
        for (v in rawMask320) {
            if (v < minVal) minVal = v
            if (v > maxVal) maxVal = v
        }
        val range = (maxVal - minVal).coerceAtLeast(1e-5f)
        for (i in rawMask320.indices) {
            val norm = ((rawMask320[i] - minVal) / range).coerceIn(0f, 1f)
            rawMask320[i] = smoothStep(0.18f, 0.58f, norm)
        }

        upscaleMaskBilinear(rawMask320, U2NET_SIZE, U2NET_SIZE, CANONICAL_SIZE, CANONICAL_SIZE)
    }

    /**
     * Converts the cropped 512×512 square image into the requested cartoon/sticker style.
     */
    suspend fun stylizeCartoon(
        square512: Bitmap,
        style: MascotCartoonStyle
    ): Bitmap = withContext(Dispatchers.Default) {
        when (style) {
            MascotCartoonStyle.CLASSIC_CARTOON -> {
                if (modelManager.isCartoonizerReady()) {
                    runWhiteboxCartoonizer(square512, modelManager.cartoonizerModelFile)
                } else {
                    applyComicInkFilter(square512)
                }
            }
            MascotCartoonStyle.ANIME_PORTRAIT -> {
                if (modelManager.isAnimeReady()) {
                    runAnimeGanPortrait(square512, modelManager.animeModelFile)
                } else if (modelManager.isCartoonizerReady()) {
                    runWhiteboxCartoonizer(square512, modelManager.cartoonizerModelFile)
                } else {
                    applyComicInkFilter(square512)
                }
            }
            MascotCartoonStyle.COMIC_INK -> applyComicInkFilter(square512)
            MascotCartoonStyle.STICKER_ORIGINAL -> applyStickerPopBoost(square512)
        }
    }

    /**
     * Normalizes both the cropped square photo and its initial alpha mask once upfront into
     * centered canonical [CANONICAL_SIZE] coordinates so subsequent brush edits map 1:1 with zero
     * shifting or rescaling under the user's finger.
     */
    suspend fun normalizeSubjectToCanonical(
        square512: Bitmap,
        rawMask512: FloatArray
    ): Pair<Bitmap, FloatArray> = withContext(Dispatchers.Default) {
        val n = CANONICAL_SIZE
        var minX = n
        var minY = n
        var maxX = -1
        var maxY = -1
        for (y in 0 until n) {
            val rowOffset = y * n
            for (x in 0 until n) {
                if (rawMask512[rowOffset + x] > 0.08f) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }

        if (maxX <= minX || maxY <= minY) {
            return@withContext square512.copy(Bitmap.Config.ARGB_8888, false) to rawMask512.copyOf()
        }

        val trimW = maxX - minX + 1
        val trimH = maxY - minY + 1
        val safeSpan = n * 0.80f
        val scale = min(safeSpan / trimW.toFloat(), safeSpan / trimH.toFloat())
        val dstW = (trimW * scale).roundToInt().coerceAtLeast(1)
        val dstH = (trimH * scale).roundToInt().coerceAtLeast(1)
        val dstLeft = (n - dstW) / 2
        val dstTop = ((n - dstH) * 0.56f).roundToInt().coerceIn(8, n - dstH - 8)

        val normSquare = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        Canvas(normSquare).drawBitmap(
            square512,
            Rect(minX, minY, maxX + 1, maxY + 1),
            Rect(dstLeft, dstTop, dstLeft + dstW, dstTop + dstH),
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        )

        val normMask = FloatArray(n * n)
        for (dy in 0 until dstH) {
            val sy = (dy / scale).coerceIn(0f, (trimH - 1).toFloat())
            val sy0 = sy.toInt().coerceIn(0, trimH - 1)
            val sy1 = min(trimH - 1, sy0 + 1)
            val fy = sy - sy0
            val dstRow = (dstTop + dy) * n
            val srcRow0 = (minY + sy0) * n
            val srcRow1 = (minY + sy1) * n
            for (dx in 0 until dstW) {
                val sx = (dx / scale).coerceIn(0f, (trimW - 1).toFloat())
                val sx0 = sx.toInt().coerceIn(0, trimW - 1)
                val sx1 = min(trimW - 1, sx0 + 1)
                val fx = sx - sx0

                val v00 = rawMask512[srcRow0 + minX + sx0]
                val v10 = rawMask512[srcRow0 + minX + sx1]
                val v01 = rawMask512[srcRow1 + minX + sx0]
                val v11 = rawMask512[srcRow1 + minX + sx1]
                val top = v00 + (v10 - v00) * fx
                val bot = v01 + (v11 - v01) * fx
                normMask[dstRow + dstLeft + dx] = (top + (bot - top) * fy).coerceIn(0f, 1f)
            }
        }

        normSquare to normMask
    }

    /**
     * Lightweight real-time alpha compositing used while dragging a brush stroke so interactive
     * erasing stays responsive without running border dilation on every touch frame.
     */
    suspend fun composeFastBrushPreview(
        stylized512: Bitmap,
        alphaMask512: FloatArray
    ): Bitmap = withContext(Dispatchers.Default) {
        val n = CANONICAL_SIZE
        val srcPixels = IntArray(n * n)
        stylized512.getPixels(srcPixels, 0, n, 0, 0, n, n)
        val outPixels = IntArray(n * n)
        for (i in 0 until n * n) {
            val a = (alphaMask512[i].coerceIn(0f, 1f) * 255f).roundToInt()
            outPixels[i] = if (a <= 2) 0 else (a shl 24) or (srcPixels[i] and 0x00FFFFFF)
        }
        Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888).apply {
            setPixels(outPixels, 0, n, 0, 0, n, n)
        }
    }

    /**
     * Composites the stylized 512×512 image with the editable alpha mask, performs edge
     * decontamination, optionally normalizes placement into canonical 512×512 and 128×128 PNG
     * bitmaps, and optionally draws a crisp die-cut sticker outline.
     */
    suspend fun composeFinalMascot(
        stylized512: Bitmap,
        alphaMask512: FloatArray,
        addStickerOutline: Boolean,
        preservePlacement: Boolean = false
    ): MascotProcessedResult = withContext(Dispatchers.Default) {
        val n = CANONICAL_SIZE
        val srcPixels = IntArray(n * n)
        stylized512.getPixels(srcPixels, 0, n, 0, 0, n, n)

        val alphaBytes = IntArray(n * n)
        var fgCount = 0
        var minX = n
        var minY = n
        var maxX = -1
        var maxY = -1

        for (y in 0 until n) {
            val rowOffset = y * n
            for (x in 0 until n) {
                val idx = rowOffset + x
                val a = (alphaMask512[idx].coerceIn(0f, 1f) * 255f).roundToInt()
                alphaBytes[idx] = a
                if (a > 16) {
                    fgCount++
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }

        val coverage = fgCount.toFloat() / (n * n).toFloat()
        val lowConfidence = coverage < 0.03f || coverage > 0.94f

        // Edge decontamination: pull semi-transparent border pixels toward nearest opaque fg color
        val maskedPixels = IntArray(n * n)
        for (y in 0 until n) {
            val rowOffset = y * n
            for (x in 0 until n) {
                val idx = rowOffset + x
                val a = alphaBytes[idx]
                if (a <= 2) {
                    maskedPixels[idx] = 0
                } else if (a >= 230) {
                    maskedPixels[idx] = (a shl 24) or (srcPixels[idx] and 0x00FFFFFF)
                } else {
                    val cleanRgb = findNearestOpaqueRgb(srcPixels, alphaBytes, n, x, y) ?: srcPixels[idx]
                    maskedPixels[idx] = (a shl 24) or (cleanRgb and 0x00FFFFFF)
                }
            }
        }

        val maskedBitmap = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        maskedBitmap.setPixels(maskedPixels, 0, n, 0, 0, n, n)

        val placedBitmap = if (preservePlacement || maxX <= minX || maxY <= minY) {
            maskedBitmap
        } else {
            val normalized = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(normalized)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            val trimW = maxX - minX + 1
            val trimH = maxY - minY + 1
            val safeSpan = (n * (if (addStickerOutline) 0.80f else 0.84f))
            val scale = min(safeSpan / trimW.toFloat(), safeSpan / trimH.toFloat())
            val dstW = (trimW * scale).roundToInt().coerceAtLeast(1)
            val dstH = (trimH * scale).roundToInt().coerceAtLeast(1)
            val dstLeft = (n - dstW) / 2
            val dstTop = ((n - dstH) * 0.56f).roundToInt().coerceIn(8, n - dstH - 8)

            canvas.drawBitmap(
                maskedBitmap,
                Rect(minX, minY, maxX + 1, maxY + 1),
                Rect(dstLeft, dstTop, dstLeft + dstW, dstTop + dstH),
                paint
            )
            maskedBitmap.recycle()
            normalized
        }

        val finalFull = if (addStickerOutline) {
            applyStickerBorder(placedBitmap, OUTLINE_RADIUS_PX).also { placedBitmap.recycle() }
        } else {
            placedBitmap
        }

        val finalThumb = Bitmap.createScaledBitmap(finalFull, THUMB_SIZE, THUMB_SIZE, true)

        MascotProcessedResult(
            fullBitmap = finalFull,
            thumbBitmap = finalThumb,
            foregroundCoverage = coverage,
            lowConfidenceWarning = lowConfidence
        )
    }

    /**
     * White-Box Cartoonization (`cartoonizer.onnx`):
     * Input `input_photo:0` [1, 512, 512, 3] NHWC BGR in [-1, 1] -> output BGR in [-1, 1].
     */
    private fun runWhiteboxCartoonizer(square512: Bitmap, modelFile: File): Bitmap {
        val n = CANONICAL_SIZE
        val pixels = IntArray(n * n)
        square512.getPixels(pixels, 0, n, 0, 0, n, n)

        val inputBuf = FloatBuffer.allocate(n * n * 3)
        val arr = inputBuf.array()
        var j = 0
        for (i in 0 until n * n) {
            val px = pixels[i]
            val r = ((px shr 16) and 0xFF) / 127.5f - 1f
            val g = ((px shr 8) and 0xFF) / 127.5f - 1f
            val b = (px and 0xFF) / 127.5f - 1f
            // BGR order as expected by cartoonizer.onnx
            arr[j++] = b
            arr[j++] = g
            arr[j++] = r
        }

        val outArr = createOrtSession(modelFile).use { session ->
            val inputName = session.inputNames.first()
            OnnxTensor.createTensor(
                ortEnv,
                inputBuf,
                longArrayOf(1L, n.toLong(), n.toLong(), 3L)
            ).use { tensor ->
                session.run(mapOf(inputName to tensor)).use { results ->
                    val outTensor = results[0] as OnnxTensor
                    val buf = outTensor.floatBuffer
                    FloatArray(buf.remaining()).also { buf.get(it) }
                }
            }
        }

        val outPixels = IntArray(n * n)
        var k = 0
        for (i in 0 until n * n) {
            val b = ((outArr[k++] + 1f) * 127.5f).roundToInt().coerceIn(0, 255)
            val g = ((outArr[k++] + 1f) * 127.5f).roundToInt().coerceIn(0, 255)
            val r = ((outArr[k++] + 1f) * 127.5f).roundToInt().coerceIn(0, 255)
            outPixels[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        return Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888).apply {
            setPixels(outPixels, 0, n, 0, 0, n, n)
        }
    }

    /**
     * AnimeGANv2 (`face_paint_512_v2_0.onnx`):
     * Input `input_image` [1, 3, 512, 512] NCHW RGB in [-1, 1] -> output NCHW RGB in [-1, 1].
     */
    private fun runAnimeGanPortrait(square512: Bitmap, modelFile: File): Bitmap {
        val n = CANONICAL_SIZE
        val plane = n * n
        val pixels = IntArray(plane)
        square512.getPixels(pixels, 0, n, 0, 0, n, n)

        val inputBuf = FloatBuffer.allocate(3 * plane)
        val arr = inputBuf.array()
        for (i in 0 until plane) {
            val px = pixels[i]
            arr[i] = ((px shr 16) and 0xFF) / 127.5f - 1f
            arr[plane + i] = ((px shr 8) and 0xFF) / 127.5f - 1f
            arr[2 * plane + i] = (px and 0xFF) / 127.5f - 1f
        }

        val outArr = createOrtSession(modelFile).use { session ->
            val inputName = session.inputNames.first()
            OnnxTensor.createTensor(
                ortEnv,
                inputBuf,
                longArrayOf(1L, 3L, n.toLong(), n.toLong())
            ).use { tensor ->
                session.run(mapOf(inputName to tensor)).use { results ->
                    val outTensor = results[0] as OnnxTensor
                    val buf = outTensor.floatBuffer
                    FloatArray(buf.remaining()).also { buf.get(it) }
                }
            }
        }

        val outPixels = IntArray(plane)
        for (i in 0 until plane) {
            val r = ((outArr[i] + 1f) * 127.5f).roundToInt().coerceIn(0, 255)
            val g = ((outArr[plane + i] + 1f) * 127.5f).roundToInt().coerceIn(0, 255)
            val b = ((outArr[2 * plane + i] + 1f) * 127.5f).roundToInt().coerceIn(0, 255)
            outPixels[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        return Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888).apply {
            setPixels(outPixels, 0, n, 0, 0, n, n)
        }
    }

    /**
     * Pure CPU Comic-Ink filter (bilateral smoothing + soft cel-quantization + ink outlines).
     * Works offline immediately even before neural models finish downloading.
     */
    private fun applyComicInkFilter(square512: Bitmap): Bitmap {
        val n = CANONICAL_SIZE
        val src = IntArray(n * n)
        square512.getPixels(src, 0, n, 0, 0, n, n)

        val smooth = IntArray(n * n)
        val radius = 2
        val sigmaColor = 38f
        for (y in 0 until n) {
            for (x in 0 until n) {
                val cIdx = y * n + x
                val cPx = src[cIdx]
                val cr = (cPx shr 16) and 0xFF
                val cg = (cPx shr 8) and 0xFF
                val cb = cPx and 0xFF

                var sumR = 0f
                var sumG = 0f
                var sumB = 0f
                var sumW = 0f

                for (dy in -radius..radius) {
                    val ny = (y + dy).coerceIn(0, n - 1)
                    for (dx in -radius..radius) {
                        val nx = (x + dx).coerceIn(0, n - 1)
                        val nPx = src[ny * n + nx]
                        val nr = (nPx shr 16) and 0xFF
                        val ng = (nPx shr 8) and 0xFF
                        val nb = nPx and 0xFF
                        val diff = abs(nr - cr) + abs(ng - cg) + abs(nb - cb)
                        val w = if (diff < sigmaColor * 3f) 1f - (diff / (sigmaColor * 3f)) else 0.05f
                        sumR += nr * w
                        sumG += ng * w
                        sumB += nb * w
                        sumW += w
                    }
                }
                val r = (sumR / sumW).roundToInt().coerceIn(0, 255)
                val g = (sumG / sumW).roundToInt().coerceIn(0, 255)
                val b = (sumB / sumW).roundToInt().coerceIn(0, 255)
                smooth[cIdx] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }

        val out = IntArray(n * n)
        val levels = 9f
        for (y in 0 until n) {
            for (x in 0 until n) {
                val idx = y * n + x
                val lPx = smooth[y * n + max(0, x - 1)]
                val rPx = smooth[y * n + min(n - 1, x + 1)]
                val uPx = smooth[max(0, y - 1) * n + x]
                val dPx = smooth[min(n - 1, y + 1) * n + x]

                val gx = luminance(rPx) - luminance(lPx)
                val gy = luminance(dPx) - luminance(uPx)
                val edge = sqrt((gx * gx + gy * gy).toFloat())
                val inkFactor = if (edge > 34f) (1f - ((edge - 34f) / 70f).coerceIn(0f, 0.72f)) else 1f

                val px = smooth[idx]
                val qr = (((((px shr 16) and 0xFF) / 255f) * levels).roundToInt() / levels * 255f)
                val qg = (((((px shr 8) and 0xFF) / 255f) * levels).roundToInt() / levels * 255f)
                val qb = ((((px and 0xFF) / 255f) * levels).roundToInt() / levels * 255f)

                val fr = (qr * inkFactor).roundToInt().coerceIn(0, 255)
                val fg = (qg * inkFactor).roundToInt().coerceIn(0, 255)
                val fb = (qb * inkFactor).roundToInt().coerceIn(0, 255)
                out[idx] = (0xFF shl 24) or (fr shl 16) or (fg shl 8) or fb
            }
        }
        return Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888).apply {
            setPixels(out, 0, n, 0, 0, n, n)
        }
    }

    private fun applyStickerPopBoost(square512: Bitmap): Bitmap {
        return square512.copy(Bitmap.Config.ARGB_8888, false)
    }

    private fun applyStickerBorder(source512: Bitmap, radius: Int): Bitmap {
        val n = source512.width
        val pixels = IntArray(n * n)
        source512.getPixels(pixels, 0, n, 0, 0, n, n)

        val borderAlpha = IntArray(n * n)
        val rSq = radius * radius
        for (y in 0 until n) {
            for (x in 0 until n) {
                val a = (pixels[y * n + x] ushr 24) and 0xFF
                if (a < 40) continue
                val y0 = max(0, y - radius)
                val y1 = min(n - 1, y + radius)
                val x0 = max(0, x - radius)
                val x1 = min(n - 1, x + radius)
                for (ny in y0..y1) {
                    val dy = ny - y
                    for (nx in x0..x1) {
                        val dx = nx - x
                        if (dx * dx + dy * dy <= rSq) {
                            val nIdx = ny * n + nx
                            if (a > borderAlpha[nIdx]) borderAlpha[nIdx] = a
                        }
                    }
                }
            }
        }

        val result = IntArray(n * n)
        for (i in 0 until n * n) {
            val fg = pixels[i]
            val fgA = (fg ushr 24) and 0xFF
            val bgA = borderAlpha[i]
            if (bgA == 0 && fgA == 0) {
                result[i] = 0
            } else if (fgA >= 250) {
                result[i] = fg
            } else {
                // Blend foreground over crisp white (#FFFFFF) sticker border
                val invFg = 255 - fgA
                val outA = min(255, fgA + (bgA * invFg) / 255)
                if (outA == 0) {
                    result[i] = 0
                } else {
                    val fgR = (fg shr 16) and 0xFF
                    val fgG = (fg shr 8) and 0xFF
                    val fgB = fg and 0xFF
                    val outR = ((fgR * fgA + 255 * bgA * invFg / 255) / outA).coerceIn(0, 255)
                    val outG = ((fgG * fgA + 255 * bgA * invFg / 255) / outA).coerceIn(0, 255)
                    val outB = ((fgB * fgA + 255 * bgA * invFg / 255) / outA).coerceIn(0, 255)
                    result[i] = (outA shl 24) or (outR shl 16) or (outG shl 8) or outB
                }
            }
        }

        return Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888).apply {
            setPixels(result, 0, n, 0, 0, n, n)
        }
    }

    private fun createOrtSession(modelFile: File): OrtSession {
        val opts = OrtSession.SessionOptions().apply {
            val cores = Runtime.getRuntime().availableProcessors().coerceIn(2, 4)
            setIntraOpNumThreads(cores)
            setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
        }
        return try {
            ortEnv.createSession(modelFile.absolutePath, opts)
        } catch (e: Exception) {
            Log.e(TAG, "Failed creating ORT session for ${modelFile.name}", e)
            throw e
        } finally {
            opts.close()
        }
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true).also {
            if (it !== bitmap) bitmap.recycle()
        }
    }

    private fun upscaleMaskBilinear(
        src: FloatArray,
        srcW: Int,
        srcH: Int,
        dstW: Int,
        dstH: Int
    ): FloatArray {
        val dst = FloatArray(dstW * dstH)
        val xRatio = (srcW - 1).toFloat() / (dstW - 1).coerceAtLeast(1)
        val yRatio = (srcH - 1).toFloat() / (dstH - 1).coerceAtLeast(1)
        for (y in 0 until dstH) {
            val sy = y * yRatio
            val y0 = sy.toInt().coerceIn(0, srcH - 1)
            val y1 = min(srcH - 1, y0 + 1)
            val fy = sy - y0
            for (x in 0 until dstW) {
                val sx = x * xRatio
                val x0 = sx.toInt().coerceIn(0, srcW - 1)
                val x1 = min(srcW - 1, x0 + 1)
                val fx = sx - x0

                val v00 = src[y0 * srcW + x0]
                val v10 = src[y0 * srcW + x1]
                val v01 = src[y1 * srcW + x0]
                val v11 = src[y1 * srcW + x1]
                val top = v00 + (v10 - v00) * fx
                val bot = v01 + (v11 - v01) * fx
                dst[y * dstW + x] = (top + (bot - top) * fy).coerceIn(0f, 1f)
            }
        }
        return dst
    }

    private fun findNearestOpaqueRgb(
        pixels: IntArray,
        alphas: IntArray,
        size: Int,
        x: Int,
        y: Int
    ): Int? {
        for (r in 1..3) {
            for (dy in -r..r) {
                val ny = y + dy
                if (ny !in 0 until size) continue
                for (dx in -r..r) {
                    val nx = x + dx
                    if (nx !in 0 until size) continue
                    val idx = ny * size + nx
                    if (alphas[idx] >= 220) return pixels[idx]
                }
            }
        }
        return null
    }

    private fun smoothStep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun luminance(px: Int): Int {
        val r = (px shr 16) and 0xFF
        val g = (px shr 8) and 0xFF
        val b = px and 0xFF
        return (r * 299 + g * 587 + b * 114) / 1000
    }
}

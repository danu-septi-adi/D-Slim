package com.dslim.storageslimmer.domain.engine

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem as Media3Item
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.TransformationRequest
import androidx.media3.transformer.Transformer
import com.dslim.storageslimmer.domain.model.CompressionMode
import com.dslim.storageslimmer.domain.model.CompressionResult
import com.dslim.storageslimmer.domain.model.CompressionStatus
import com.dslim.storageslimmer.domain.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume

/**
 * Engine kompresi video hardware-accelerated menggunakan AndroidX Media3 Transformer.
 * Re-encode video ke H.265/HEVC (MediaCodec) agar cepat, hemat baterai, dan tidak overheat.
 *
 * Catatan perbandingan dengan FFmpegKit:
 * - Media3 Transformer (rekomendasi utama MVP): Ukuran APK kecil, akselerasi hardware GPU/VPU,
 *   integrasi native Scoped Storage Uri.
 * - FFmpegKit (opsional): Mendukung kontrol CRF manual (`-c:v libx265 -crf 23 -c:a copy`),
 *   namun berbasis software encoding (lebih lambat, lebih panas, boros baterai) dan ukuran APK besar.
 */
@OptIn(UnstableApi::class)
class VideoCompressor(private val context: Context) {

    suspend fun compress(
        item: MediaItem,
        mode: CompressionMode,
        stagingDir: File,
        onProgress: (Int) -> Unit = {}
    ): CompressionResult {
        if (!stagingDir.exists()) stagingDir.mkdirs()

        val outName = MetadataHelper.buildOutputFileName(item.displayName, "mp4")
        val tempOutput = File(stagingDir, "${System.nanoTime()}_$outName")

        val exportSuccess = withContext(Dispatchers.Main) {
            runTransformer(item, mode, tempOutput, onProgress)
        }

        return withContext(Dispatchers.IO) {
            when {
                exportSuccess.isFailure -> {
                    tempOutput.delete()
                    CompressionResult(
                        item = item,
                        originalSizeBytes = item.sizeBytes,
                        compressedSizeBytes = item.sizeBytes,
                        status = CompressionStatus.FAILED,
                        errorMessage = exportSuccess.exceptionOrNull()?.localizedMessage
                            ?: "Gagal melakukan transcode video ke HEVC."
                    )
                }

                !tempOutput.exists() || tempOutput.length() <= 0L || tempOutput.length() >= item.sizeBytes -> {
                    tempOutput.delete()
                    CompressionResult(
                        item = item,
                        stagingFilePath = null,
                        originalSizeBytes = item.sizeBytes,
                        compressedSizeBytes = item.sizeBytes,
                        status = CompressionStatus.SKIPPED_LARGER,
                        errorMessage = "Hasil video HEVC tidak lebih kecil dari file asli."
                    )
                }

                else -> {
                    CompressionResult(
                        item = item,
                        stagingFilePath = tempOutput.absolutePath,
                        originalSizeBytes = item.sizeBytes,
                        compressedSizeBytes = tempOutput.length(),
                        status = CompressionStatus.READY_FOR_REVIEW
                    )
                }
            }
        }
    }

    private suspend fun runTransformer(
        item: MediaItem,
        mode: CompressionMode,
        outputFile: File,
        onProgress: (Int) -> Unit
    ): Result<ExportResult> = suspendCancellableCoroutine { cont ->
        val transformationRequest = TransformationRequest.Builder()
            .setVideoMimeType(MimeTypes.VIDEO_H265)
            // Audio diset ke AAC (jika perlu remux/copy murni, gunakan FFmpegKit -c:a copy)
            .setAudioMimeType(MimeTypes.AUDIO_AAC)
            .build()

        val transformer = Transformer.Builder(context)
            .setTransformationRequest(transformationRequest)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    onProgress(100)
                    if (cont.isActive) cont.resume(Result.success(exportResult))
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    if (cont.isActive) cont.resume(Result.failure(exportException))
                }
            })
            .build()

        val media3Item = Media3Item.fromUri(item.uri)
        val videoEffects = if (mode == CompressionMode.MAX_SAVER || mode == CompressionMode.ULTRA_MAX) {
            listOf(Presentation.createForHeight(mode.videoMaxHeight))
        } else {
            emptyList()
        }

        val editedMediaItem = EditedMediaItem.Builder(media3Item)
            .setEffects(Effects(emptyList(), videoEffects))
            .build()

        transformer.start(editedMediaItem, outputFile.absolutePath)

        // Polling progres sederhana selama transformer aktif
        val progressHolder = ProgressHolder()
        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        val progressRunnable = object : Runnable {
            override fun run() {
                if (!cont.isActive) return
                val state = transformer.getProgress(progressHolder)
                if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                    onProgress(progressHolder.progress)
                }
                handler.postDelayed(this, 400L)
            }
        }
        handler.post(progressRunnable)

        cont.invokeOnCancellation {
            handler.removeCallbacks(progressRunnable)
            transformer.cancel()
            outputFile.delete()
        }
    }
}

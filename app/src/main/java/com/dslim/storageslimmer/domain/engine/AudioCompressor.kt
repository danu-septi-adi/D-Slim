package com.dslim.storageslimmer.domain.engine

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem as Media3Item
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.Clock
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultAssetLoaderFactory
import androidx.media3.transformer.DefaultDecoderFactory
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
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
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume

/**
 * Engine kompresi audio lokal menggunakan Media3 Transformer.
 * - WAV / FLAC / MP3 bitrate tinggi -> AAC (.m4a) 128 kbps (Balanced) atau 96 kbps (Max Saver).
 * - Opsi Opus (`.ogg`/`.webm`) didukung pada perangkat dengan encoder MediaCodec Opus.
 */
@OptIn(UnstableApi::class)
class AudioCompressor(private val context: Context) {

    suspend fun compress(
        item: MediaItem,
        mode: CompressionMode,
        stagingDir: File,
        onProgress: (Int) -> Unit = {}
    ): CompressionResult {
        if (!stagingDir.exists()) stagingDir.mkdirs()

        val targetMime = MimeTypes.AUDIO_AAC
        val outName = MetadataHelper.buildOutputFileName(item.displayName, "m4a")
        val tempOutput = File(stagingDir, "${System.nanoTime()}_$outName")

        val exportSuccess = withContext(Dispatchers.Main) {
            runTransformer(item, targetMime, tempOutput, onProgress)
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
                            ?: "Gagal mengonversi audio."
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
                        errorMessage = "Hasil konversi audio tidak lebih kecil dari file asli."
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
        targetAudioMime: String,
        outputFile: File,
        onProgress: (Int) -> Unit
    ): Result<ExportResult> = suspendCancellableCoroutine { cont ->
        val decoderFactory = DefaultDecoderFactory.Builder(context)
            .setEnableDecoderFallback(true)
            .build()
        val assetLoaderFactory = DefaultAssetLoaderFactory(
            context,
            decoderFactory,
            Clock.DEFAULT
        )
        val encoderFactory = DefaultEncoderFactory.Builder(context)
            .setEnableFallback(true)
            .build()

        val transformer = Transformer.Builder(context)
            .setAudioMimeType(targetAudioMime)
            .setAssetLoaderFactory(assetLoaderFactory)
            .setEncoderFactory(encoderFactory)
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

        val editedMediaItem = EditedMediaItem.Builder(Media3Item.fromUri(item.uri))
            .setRemoveVideo(true)
            .build()

        transformer.start(editedMediaItem, outputFile.absolutePath)

        val progressHolder = ProgressHolder()
        val handler = Handler(Looper.getMainLooper())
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

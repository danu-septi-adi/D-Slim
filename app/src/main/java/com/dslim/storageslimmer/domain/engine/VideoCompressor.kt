package com.dslim.storageslimmer.domain.engine

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem as Media3Item
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.Clock
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultAssetLoaderFactory
import androidx.media3.transformer.DefaultDecoderFactory
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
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
 * Engine kompresi video hardware-accelerated menggunakan AndroidX Media3 Transformer.
 * Re-encode video ke H.265/HEVC (MediaCodec) dengan fallback otomatis ke H.264,
 * fallback software decoder (untuk video 10-bit HDR / .MOV di chipset budget),
 * serta OpenGL HDR-to-SDR tone mapping agar kompatibel di sebanyak mungkin perangkat Android.
 */
@OptIn(UnstableApi::class)
class VideoCompressor(private val context: Context) {

    private data class AttemptSpec(
        val label: String,
        val videoMime: String,
        val useResizeEffect: Boolean,
        val hdrMode: Int
    )

    suspend fun compress(
        item: MediaItem,
        mode: CompressionMode,
        stagingDir: File,
        onProgress: (Int) -> Unit = {}
    ): CompressionResult {
        if (!stagingDir.exists()) stagingDir.mkdirs()

        val outName = MetadataHelper.buildOutputFileName(item.displayName, "mp4")
        val tempOutput = File(stagingDir, "${System.nanoTime()}_$outName")

        val shouldResize = mode == CompressionMode.MAX_SAVER || mode == CompressionMode.ULTRA_MAX
        val audioAlreadyAac = isAudioAlreadyAac(item)
        val attempts = listOf(
            // 1. Tercepat: HEVC native (tanpa overhead OpenGL tone-map untuk video SDR biasa)
            AttemptSpec(
                label = "HEVC+Fast",
                videoMime = MimeTypes.VIDEO_H265,
                useResizeEffect = shouldResize,
                hdrMode = Composition.HDR_MODE_KEEP_HDR
            ),
            // 2. Fallback HDR: HEVC + HDR-to-SDR tone mapping
            AttemptSpec(
                label = "HEVC+ToneMap",
                videoMime = MimeTypes.VIDEO_H265,
                useResizeEffect = shouldResize,
                hdrMode = Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL
            ),
            // 3. Fallback codec: H.264 (didukung 99.9% encoder Android) + HDR-to-SDR
            AttemptSpec(
                label = "H264+ToneMap",
                videoMime = MimeTypes.VIDEO_H264,
                useResizeEffect = shouldResize,
                hdrMode = Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL
            ),
            // 4. Fallback aman tanpa efek resize (mengatasi batasan alignment encoder lama/budget)
            AttemptSpec(
                label = "H264+Safe",
                videoMime = MimeTypes.VIDEO_H264,
                useResizeEffect = false,
                hdrMode = Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL
            )
        )

        var lastError: Throwable? = null
        var succeeded = false

        for (spec in attempts) {
            if (tempOutput.exists()) tempOutput.delete()
            val result = withContext(Dispatchers.Main) {
                runTransformer(item, mode, tempOutput, spec, audioAlreadyAac, onProgress)
            }
            if (result.isSuccess) {
                succeeded = true
                break
            }
            lastError = result.exceptionOrNull()
            // Fast-fail jika decoder hardware/software perangkat memang menolak 10-bit HDR
            val msg = lastError?.localizedMessage.orEmpty()
            if (msg.contains("hev1.08", ignoreCase = true) && msg.contains("color-transfer=7", ignoreCase = true)) {
                break
            }
        }

        return withContext(Dispatchers.IO) {
            when {
                !succeeded -> {
                    tempOutput.delete()
                    val rawMsg = lastError?.localizedMessage.orEmpty()
                    val friendlyMsg = if (
                        rawMsg.contains("c2.unisoc.hevc.decoder", ignoreCase = true) ||
                        rawMsg.contains("hev1.08", ignoreCase = true) ||
                        rawMsg.contains("color-transfer=7", ignoreCase = true)
                    ) {
                        "Codec perangkat ini belum mendukung decode video 10-bit HDR (file asli tetap aman)."
                    } else {
                        rawMsg.ifBlank { "Gagal melakukan transcode video." }
                    }
                    CompressionResult(
                        item = item,
                        originalSizeBytes = item.sizeBytes,
                        compressedSizeBytes = item.sizeBytes,
                        status = CompressionStatus.FAILED,
                        errorMessage = friendlyMsg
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
                        errorMessage = "Hasil kompresi video tidak lebih kecil dari file asli."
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

    private fun isAudioAlreadyAac(item: MediaItem): Boolean {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(context, item.uri, null)
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    return mime.equals(MimeTypes.AUDIO_AAC, ignoreCase = true)
                }
            }
            false
        } catch (_: Exception) {
            false
        } finally {
            runCatching { extractor.release() }
        }
    }

    private suspend fun runTransformer(
        item: MediaItem,
        mode: CompressionMode,
        outputFile: File,
        spec: AttemptSpec,
        audioAlreadyAac: Boolean,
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

        val transformerBuilder = Transformer.Builder(context)
            .setVideoMimeType(spec.videoMime)
            .setAssetLoaderFactory(assetLoaderFactory)
            .setEncoderFactory(encoderFactory)
        // Skip re-encode audio jika track audio sudah AAC agar lebih cepat & hemat CPU
        if (!audioAlreadyAac) {
            transformerBuilder.setAudioMimeType(MimeTypes.AUDIO_AAC)
        }
        val transformer = transformerBuilder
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
        val videoEffects = if (spec.useResizeEffect) {
            listOf(Presentation.createForHeight(mode.videoMaxHeight))
        } else {
            emptyList()
        }

        val editedMediaItem = EditedMediaItem.Builder(media3Item)
            .setEffects(Effects(emptyList(), videoEffects))
            .build()

        val composition = Composition.Builder(EditedMediaItemSequence(editedMediaItem))
            .setHdrMode(spec.hdrMode)
            .build()

        transformer.start(composition, outputFile.absolutePath)

        // Polling progres real-time selama transformer aktif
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

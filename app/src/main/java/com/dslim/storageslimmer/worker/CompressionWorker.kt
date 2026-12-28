package com.dslim.storageslimmer.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.dslim.storageslimmer.R
import com.dslim.storageslimmer.data.local.AppDatabase
import com.dslim.storageslimmer.data.local.CompressionHistoryEntity
import com.dslim.storageslimmer.data.repository.MediaScannerRepository
import com.dslim.storageslimmer.domain.engine.ArchiveCompressor
import com.dslim.storageslimmer.domain.engine.AudioCompressor
import com.dslim.storageslimmer.domain.engine.ImageCompressor
import com.dslim.storageslimmer.domain.engine.MetadataHelper
import com.dslim.storageslimmer.domain.engine.PdfCompressor
import com.dslim.storageslimmer.domain.engine.VideoCompressor
import com.dslim.storageslimmer.domain.engine.ZipDocumentCompressor
import com.dslim.storageslimmer.domain.model.CompressionMode
import com.dslim.storageslimmer.domain.model.CompressionStatus
import com.dslim.storageslimmer.domain.model.MediaType
import com.dslim.storageslimmer.domain.util.FormatUtils
import java.io.File

/**
 * WorkManager Worker dengan Foreground Service notification (dataSync)
 * agar kompresi batch tidak di-kill OS saat aplikasi diminimalkan / layar mati.
 */
class CompressionWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    private val notificationManager =
        appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    override suspend fun doWork(): Result {
        val uriStrings = inputData.getStringArray(KEY_URIS) ?: return Result.failure()
        val modeName = inputData.getString(KEY_MODE) ?: CompressionMode.BALANCED.name
        val mode = runCatching { CompressionMode.valueOf(modeName) }
            .getOrDefault(CompressionMode.BALANCED)

        if (uriStrings.isEmpty()) return Result.success()

        ensureNotificationChannel()
        setForeground(createForegroundInfo(0, uriStrings.size, "Menyiapkan file media..."))

        val scanner = MediaScannerRepository(applicationContext)
        val imageCompressor = ImageCompressor(applicationContext)
        val videoCompressor = VideoCompressor(applicationContext)
        val audioCompressor = AudioCompressor(applicationContext)
        val pdfCompressor = PdfCompressor(applicationContext)
        val documentCompressor = ZipDocumentCompressor(applicationContext)
        val archiveCompressor = ArchiveCompressor(applicationContext)
        val historyDao = AppDatabase.getInstance(applicationContext).historyDao()

        val stagingDir = File(applicationContext.cacheDir, "staging_compressed")
        if (!stagingDir.exists()) stagingDir.mkdirs()

        val items = scanner.resolvePickedUris(uriStrings.map(Uri::parse))
        var totalBefore = 0L
        var totalAfter = 0L
        var processed = 0
        var skipped = 0
        var failed = 0

        items.forEachIndexed { index, item ->
            if (isStopped) return Result.failure()

            setForeground(
                createForegroundInfo(index, items.size, "Mengompres ${item.displayName}")
            )
            setProgress(
                workDataOf(
                    KEY_PROGRESS_CURRENT to index,
                    KEY_PROGRESS_TOTAL to items.size,
                    KEY_PROGRESS_NAME to item.displayName,
                    KEY_PROGRESS_FILE_PCT to 0
                )
            )

            var lastReportedPct = -1
            val fileStartMs = System.currentTimeMillis()
            val reportSubProgress: (Int) -> Unit = { pct ->
                val clamped = pct.coerceIn(0, 100)
                if (clamped != lastReportedPct && clamped % 2 == 0) {
                    lastReportedPct = clamped
                    val etaSuffix = if (clamped in 4..99) {
                        val elapsedMs = (System.currentTimeMillis() - fileStartMs).coerceAtLeast(1L)
                        val remainSec = (((elapsedMs * (100 - clamped)) / clamped) / 1000L).coerceAtLeast(1L)
                        if (remainSec >= 60) {
                            " • ±${remainSec / 60}m ${remainSec % 60}d"
                        } else {
                            " • ±${remainSec}d"
                        }
                    } else {
                        ""
                    }
                    val label = "${item.displayName} ($clamped%$etaSuffix)"
                    setForegroundAsync(
                        createForegroundInfo(index, items.size, "Mengompres $label")
                    )
                    setProgressAsync(
                        workDataOf(
                            KEY_PROGRESS_CURRENT to index,
                            KEY_PROGRESS_TOTAL to items.size,
                            KEY_PROGRESS_NAME to label,
                            KEY_PROGRESS_FILE_PCT to clamped
                        )
                    )
                }
            }

            val result = when (item.mediaType) {
                MediaType.IMAGE -> imageCompressor.compress(item, mode, stagingDir)
                MediaType.VIDEO -> videoCompressor.compress(item, mode, stagingDir, onProgress = reportSubProgress)
                MediaType.AUDIO -> audioCompressor.compress(item, mode, stagingDir, onProgress = reportSubProgress)
                MediaType.PDF -> pdfCompressor.compress(item, mode, stagingDir, onProgress = reportSubProgress)
                MediaType.DOCUMENT -> documentCompressor.compress(item, mode, stagingDir)
                MediaType.ARCHIVE -> archiveCompressor.compress(item, mode, stagingDir)
                MediaType.UNSUPPORTED -> null
            } ?: return@forEachIndexed

            totalBefore += result.originalSizeBytes

            var publishedUri: Uri? = null
            when (result.status) {
                CompressionStatus.READY_FOR_REVIEW -> {
                    processed++
                    totalAfter += result.compressedSizeBytes

                    // Simpan hasil ke MediaStore dengan tanggal asli terjaga, TANPA menghapus asli
                    val stagingFile = result.stagingFilePath?.let(::File)
                    if (stagingFile != null && stagingFile.exists()) {
                        val (ext, outMime) = FormatUtils.outputExtensionAndMime(item)
                        val outName = MetadataHelper.buildOutputFileName(item.displayName, ext)
                        publishedUri = MetadataHelper.publishToMediaStore(
                            context = applicationContext,
                            originalItem = item,
                            stagingFile = stagingFile,
                            outputDisplayName = outName,
                            outputMimeType = outMime
                        )
                        // Setelah terpublikasi ke MediaStore, bersihkan staging cache
                        if (publishedUri != null) {
                            stagingFile.delete()
                        }
                    }
                }
                CompressionStatus.SKIPPED_LARGER -> {
                    skipped++
                    totalAfter += result.originalSizeBytes
                }
                else -> {
                    failed++
                    totalAfter += result.originalSizeBytes
                }
            }

            historyDao.insert(
                CompressionHistoryEntity(
                    originalUri = item.uri.toString(),
                    displayName = item.displayName,
                    mediaType = item.mediaType.name,
                    mimeType = item.mimeType,
                    originalSizeBytes = result.originalSizeBytes,
                    compressedSizeBytes = result.compressedSizeBytes,
                    stagingFilePath = if (publishedUri == null) result.stagingFilePath else null,
                    compressedMediaStoreUri = publishedUri?.toString(),
                    status = result.status.name,
                    isMediaStoreItem = item.isMediaStoreItem,
                    errorMessage = result.errorMessage
                )
            )
        }

        val outputData: Data = workDataOf(
            KEY_TOTAL_BEFORE to totalBefore,
            KEY_TOTAL_AFTER to totalAfter,
            KEY_PROCESSED_COUNT to processed,
            KEY_SKIPPED_COUNT to skipped,
            KEY_FAILED_COUNT to failed
        )

        setForeground(createForegroundInfo(items.size, items.size, "Kompresi selesai! Menunggu review."))
        return Result.success(outputData)
    }

    private fun ensureNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            applicationContext.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = applicationContext.getString(R.string.notification_channel_desc)
        }
        notificationManager.createNotificationChannel(channel)
    }

    private fun createForegroundInfo(current: Int, total: Int, statusText: String): ForegroundInfo {
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("D-Slim (${current}/${total})")
            .setContentText(statusText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(total.coerceAtLeast(1), current.coerceAtLeast(0), false)
            .build()

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        const val CHANNEL_ID = "compression_progress_channel"
        const val NOTIFICATION_ID = 1001

        const val KEY_URIS = "key_uris"
        const val KEY_MODE = "key_mode"
        const val KEY_PROGRESS_CURRENT = "key_progress_current"
        const val KEY_PROGRESS_TOTAL = "key_progress_total"
        const val KEY_PROGRESS_NAME = "key_progress_name"
        const val KEY_PROGRESS_FILE_PCT = "key_progress_file_pct"

        const val KEY_TOTAL_BEFORE = "key_total_before"
        const val KEY_TOTAL_AFTER = "key_total_after"
        const val KEY_PROCESSED_COUNT = "key_processed_count"
        const val KEY_SKIPPED_COUNT = "key_skipped_count"
        const val KEY_FAILED_COUNT = "key_failed_count"

        fun enqueue(context: Context, uris: List<Uri>, mode: CompressionMode): java.util.UUID {
            val request = OneTimeWorkRequestBuilder<CompressionWorker>()
                .setInputData(
                    workDataOf(
                        KEY_URIS to uris.map(Uri::toString).toTypedArray(),
                        KEY_MODE to mode.name
                    )
                )
                .build()
            WorkManager.getInstance(context).enqueue(request)
            return request.id
        }
    }
}

package com.dslim.storageslimmer.domain.engine

import android.content.Context
import com.dslim.storageslimmer.domain.model.CompressionMode
import com.dslim.storageslimmer.domain.model.CompressionResult
import com.dslim.storageslimmer.domain.model.CompressionStatus
import com.dslim.storageslimmer.domain.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Engine kompresi arsip & file teks/data (`.zip`, `.txt`, `.csv`, `.json`, `.xml`, `.log`).
 * - Jika input `.zip`: delegasikan ke `ZipDocumentCompressor` untuk re-pack `BEST_COMPRESSION`
 *   sekaligus mengoptimasi gambar besar di dalamnya.
 * - Jika input teks/data: arsipkan ke `.zip` dengan `Deflater.BEST_COMPRESSION`.
 */
class ArchiveCompressor(private val context: Context) {

    private val zipOptimizer = ZipDocumentCompressor(context)

    suspend fun compress(
        item: MediaItem,
        mode: CompressionMode,
        stagingDir: File
    ): CompressionResult = withContext(Dispatchers.IO) {
        val ext = item.displayName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        if (ext == "zip") {
            return@withContext zipOptimizer.compress(item, mode, stagingDir)
        }

        var tempOutput: File? = null
        try {
            if (!stagingDir.exists()) stagingDir.mkdirs()

            val outName = MetadataHelper.buildOutputFileName(item.displayName, "zip")
            tempOutput = File(stagingDir, "${System.nanoTime()}_$outName")

            context.contentResolver.openInputStream(item.uri)?.use { input ->
                ZipOutputStream(FileOutputStream(tempOutput)).use { zos ->
                    zos.setLevel(Deflater.BEST_COMPRESSION)
                    zos.putNextEntry(ZipEntry(item.displayName))
                    input.copyTo(zos)
                    zos.closeEntry()
                }
            } ?: return@withContext failResult(item, "Gagal membaca file untuk diarsipkan.")

            val compressedSize = tempOutput.length()
            if (compressedSize <= 0L || compressedSize >= item.sizeBytes) {
                tempOutput.delete()
                return@withContext CompressionResult(
                    item = item,
                    stagingFilePath = null,
                    originalSizeBytes = item.sizeBytes,
                    compressedSizeBytes = item.sizeBytes,
                    status = CompressionStatus.SKIPPED_LARGER,
                    errorMessage = "Hasil arsip ZIP tidak lebih kecil dari file asli."
                )
            }

            CompressionResult(
                item = item,
                stagingFilePath = tempOutput.absolutePath,
                originalSizeBytes = item.sizeBytes,
                compressedSizeBytes = compressedSize,
                status = CompressionStatus.READY_FOR_REVIEW
            )
        } catch (e: Exception) {
            tempOutput?.delete()
            failResult(item, e.localizedMessage ?: "Gagal mengompres file ke ZIP.")
        }
    }

    private fun failResult(item: MediaItem, message: String) = CompressionResult(
        item = item,
        originalSizeBytes = item.sizeBytes,
        compressedSizeBytes = item.sizeBytes,
        status = CompressionStatus.FAILED,
        errorMessage = message
    )
}

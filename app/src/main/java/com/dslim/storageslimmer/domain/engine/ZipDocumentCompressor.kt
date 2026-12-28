package com.dslim.storageslimmer.domain.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.dslim.storageslimmer.domain.model.CompressionMode
import com.dslim.storageslimmer.domain.model.CompressionResult
import com.dslim.storageslimmer.domain.model.CompressionStatus
import com.dslim.storageslimmer.domain.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Engine optimasi dokumen berbasis kontainer ZIP (0 dependensi eksternal):
 * Mendukung: `.docx`, `.xlsx`, `.pptx`, `.odt`, `.ods`, `.odp`, `.epub`.
 *
 * Cara kerja (100% lossless untuk teks, tabel, rumus, dan layout!):
 * - Membaca setiap entri di dalam file dokumen (ZIP).
 * - Untuk gambar raster berukuran besar di dalamnya (`.jpg`, `.jpeg`, `.png`, `.bmp`),
 *   lakukan kompresi ulang (dan downscale bila melebihi batas mode).
 * - Jika gambar hasil kompresi lebih kecil, ganti entri gambar tersebut (tetap mempertahankan
 *   nama & ekstensi entri asli agar struktur XML dokumen tidak rusak).
 * - Semua entri XML/teks/font dikemas ulang dengan `Deflater.BEST_COMPRESSION`.
 */
class ZipDocumentCompressor(private val context: Context) {

    suspend fun compress(
        item: MediaItem,
        mode: CompressionMode,
        stagingDir: File
    ): CompressionResult = withContext(Dispatchers.IO) {
        var tempOutput: File? = null
        try {
            if (!stagingDir.exists()) stagingDir.mkdirs()

            val originalExt = item.displayName.substringAfterLast('.', "zip").lowercase(Locale.ROOT)
            val outName = MetadataHelper.buildOutputFileName(item.displayName, originalExt)
            tempOutput = File(stagingDir, "${System.nanoTime()}_$outName")

            context.contentResolver.openInputStream(item.uri)?.use { inputStream ->
                ZipInputStream(inputStream).use { zis ->
                    ZipOutputStream(FileOutputStream(tempOutput)).use { zos ->
                        zos.setLevel(Deflater.BEST_COMPRESSION)

                        var entry: ZipEntry? = zis.nextEntry
                        while (entry != null) {
                            if (entry.isDirectory) {
                                zos.putNextEntry(ZipEntry(entry.name))
                                zos.closeEntry()
                                zis.closeEntry()
                                entry = zis.nextEntry
                                continue
                            }

                            val rawBytes = zis.readBytes()
                            val entryName = entry.name
                            val ext = entryName.substringAfterLast('.', "").lowercase(Locale.ROOT)

                            val finalBytes = if (ext in OPTIMIZABLE_IMAGE_EXTS && rawBytes.size > MIN_IMAGE_BYTES) {
                                tryOptimizeEmbeddedImage(rawBytes, ext, mode)
                            } else {
                                rawBytes
                            }

                            val outEntry = ZipEntry(entryName).apply {
                                time = entry.time
                            }
                            zos.putNextEntry(outEntry)
                            zos.write(finalBytes)
                            zos.closeEntry()
                            zis.closeEntry()

                            entry = zis.nextEntry
                        }
                    }
                }
            } ?: return@withContext failResult(item, "Gagal membuka dokumen.")

            val compressedSize = tempOutput.length()
            if (compressedSize <= 0L || compressedSize >= item.sizeBytes) {
                tempOutput.delete()
                return@withContext CompressionResult(
                    item = item,
                    stagingFilePath = null,
                    originalSizeBytes = item.sizeBytes,
                    compressedSizeBytes = item.sizeBytes,
                    status = CompressionStatus.SKIPPED_LARGER,
                    errorMessage = "Dokumen sudah optimal; ukuran tidak bisa diperkecil lagi."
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
            failResult(item, e.localizedMessage ?: "Gagal mengoptimasi dokumen.")
        }
    }

    private fun tryOptimizeEmbeddedImage(
        rawBytes: ByteArray,
        ext: String,
        mode: CompressionMode
    ): ByteArray {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return rawBytes

        val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, mode.docMaxImageDim)
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val bitmap = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
            ?: return rawBytes

        return try {
            val out = ByteArrayOutputStream()
            // Pertahankan format JPEG/PNG asli agar referensi Content_Types.xml Office tetap valid
            val ok = when (ext) {
                "jpg", "jpeg" ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, mode.docImageQuality, out)
                else ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 90, out)
            }
            if (!ok) rawBytes
            else {
                val candidate = out.toByteArray()
                if (candidate.size < rawBytes.size) candidate else rawBytes
            }
        } finally {
            bitmap.recycle()
        }
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var inSampleSize = 1
        val longest = maxOf(width, height)
        while (longest / inSampleSize > maxDim) {
            inSampleSize *= 2
        }
        return inSampleSize
    }

    private fun failResult(item: MediaItem, message: String) = CompressionResult(
        item = item,
        originalSizeBytes = item.sizeBytes,
        compressedSizeBytes = item.sizeBytes,
        status = CompressionStatus.FAILED,
        errorMessage = message
    )

    companion object {
        private val OPTIMIZABLE_IMAGE_EXTS = setOf("jpg", "jpeg", "png", "bmp")
        private const val MIN_IMAGE_BYTES = 48 * 1024 // Abaikan ikon kecil < 48 KB
    }
}

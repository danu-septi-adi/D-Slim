package com.dslim.storageslimmer.domain.engine

import android.content.Context
import com.dslim.storageslimmer.domain.model.CompressionResult
import com.dslim.storageslimmer.domain.model.CompressionStatus
import com.dslim.storageslimmer.domain.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Adapter opsional untuk **qpdf (native C++)** guna melakukan optimasi PDF secara lossless:
 * - Menjaga teks tetap searchable & vektor tetap tajam
 * - Mengompres ulang object streams (`FlateDecode` / `--object-streams=generate`)
 * - Linearisasi untuk pembukaan cepat di perangkat mobile
 *
 * Jika library native `libqpdf_jni.so` / executable `libqpdf.so` belum dibundel di APK,
 * adapter ini mengembalikan `null` sehingga `PdfCompressor` otomatis memakai fallback
 * Android Native (`PdfRenderer` + `PdfDocument`).
 *
 * Lihat panduan build NDK lengkap di `QPDF_INTEGRATION.md`.
 */
object QpdfLosslessOptimizer {

    @Volatile
    private var nativeLibLoaded: Boolean? = null

    fun isAvailable(): Boolean {
        nativeLibLoaded?.let { return it }
        val loaded = try {
            System.loadLibrary("qpdf_jni")
            true
        } catch (_: UnsatisfiedLinkError) {
            false
        }
        nativeLibLoaded = loaded
        return loaded
    }

    /**
     * Bridge JNI opsional — diimplementasikan di C++ (`qpdf_jni.cpp`) bila NDK aktif.
     * Menjalankan equivalent:
     * `qpdf --stream-data=compress --recompress-flate --object-streams=generate --linearize <in> <out>`
     *
     * @return 0 jika sukses, non-zero jika gagal.
     */
    @JvmStatic
    private external fun nativeOptimizePdf(inputPath: String, outputPath: String): Int

    suspend fun tryOptimizeLossless(
        context: Context,
        item: MediaItem,
        stagingDir: File
    ): CompressionResult? = withContext(Dispatchers.IO) {
        if (!isAvailable()) return@withContext null

        val tempInput = File(stagingDir, "${System.nanoTime()}_in.pdf")
        val outName = MetadataHelper.buildOutputFileName(item.displayName, "pdf")
        val tempOutput = File(stagingDir, "${System.nanoTime()}_$outName")

        try {
            context.contentResolver.openInputStream(item.uri)?.use { input ->
                FileOutputStream(tempInput).use { output -> input.copyTo(output) }
            } ?: return@withContext null

            val exitCode = nativeOptimizePdf(tempInput.absolutePath, tempOutput.absolutePath)
            if (exitCode != 0 || !tempOutput.exists()) {
                tempOutput.delete()
                return@withContext null
            }

            val compressedSize = tempOutput.length()
            if (compressedSize <= 0L || compressedSize >= item.sizeBytes) {
                tempOutput.delete()
                return@withContext CompressionResult(
                    item = item,
                    stagingFilePath = null,
                    originalSizeBytes = item.sizeBytes,
                    compressedSizeBytes = item.sizeBytes,
                    status = CompressionStatus.SKIPPED_LARGER,
                    errorMessage = "PDF lossless (qpdf) sudah optimal; tidak ada pengurangan ukuran."
                )
            }

            CompressionResult(
                item = item,
                stagingFilePath = tempOutput.absolutePath,
                originalSizeBytes = item.sizeBytes,
                compressedSizeBytes = compressedSize,
                status = CompressionStatus.READY_FOR_REVIEW
            )
        } catch (_: Throwable) {
            tempOutput.delete()
            null
        } finally {
            tempInput.delete()
        }
    }
}

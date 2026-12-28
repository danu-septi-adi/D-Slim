package com.dslim.storageslimmer.domain.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import com.dslim.storageslimmer.domain.model.CompressionMode
import com.dslim.storageslimmer.domain.model.CompressionResult
import com.dslim.storageslimmer.domain.model.CompressionStatus
import com.dslim.storageslimmer.domain.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Engine kompresi gambar lokal menggunakan Android Native Bitmap.compress() -> WebP.
 * - PNG/grafis dengan transparansi -> WEBP_LOSSLESS (atau lossless kualitas 100 di API < 30).
 * - Foto (JPG/BMP/PNG tanpa alpha) -> WEBP_LOSSY kualitas 82–85% (mode Balanced) atau 75% (Max Saver).
 *
 * Catatan AVIF (API 34+):
 * Android 14+ menambahkan decoding AVIF/HEIF bawaan yang baik, namun `Bitmap.CompressFormat`
 * standar belum menyediakan `AVIF` di semua vendor ROM. Untuk encoding AVIF lintas perangkat,
 * gunakan library opsional `org.aomedia.avif.android:avif` (libavif JNI) atau MediaCodec AV1
 * hardware encoder jika tersedia.
 */
class ImageCompressor(private val context: Context) {

    suspend fun compress(
        item: MediaItem,
        mode: CompressionMode,
        stagingDir: File
    ): CompressionResult = withContext(Dispatchers.IO) {
        var bitmap: Bitmap? = null
        var tempOutput: File? = null

        try {
            if (!stagingDir.exists()) stagingDir.mkdirs()

            // 1. Decode bitmap secara hemat memori (ARBG_8888 tetap dibutuhkan untuk deteksi alpha)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(item.uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }

            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                return@withContext failResult(item, "Gagal membaca dimensi gambar.")
            }

            // Pada mode Hemat Maksimal (2560px) & Ultra Maksimal (1280px), batasi sisi terpanjang
            val sampleSize = when (mode) {
                CompressionMode.ULTRA_MAX ->
                    calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDimension = 1280)
                CompressionMode.MAX_SAVER ->
                    calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDimension = 2560)
                CompressionMode.BALANCED -> 1
            }

            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }

            bitmap = context.contentResolver.openInputStream(item.uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            } ?: return@withContext failResult(item, "Gagal mendekode gambar.")

            // 2. Pilih format WebP: lossless untuk PNG/transparansi, lossy untuk foto
            val isPngOrGraphics = item.mimeType.equals("image/png", ignoreCase = true) ||
                item.displayName.endsWith(".png", ignoreCase = true)
            val useLossless = isPngOrGraphics && bitmap.hasAlpha()

            val compressFormat = selectWebpFormat(useLossless)
            val quality = if (useLossless) 100 else mode.photoWebpQuality

            val outName = MetadataHelper.buildOutputFileName(item.displayName, "webp")
            tempOutput = File(stagingDir, "${System.nanoTime()}_$outName")

            // 3. Kompres ke folder staging (tidak menyentuh file asli)
            FileOutputStream(tempOutput).use { out ->
                val ok = bitmap.compress(compressFormat, quality, out)
                if (!ok) {
                    return@withContext failResult(item, "Bitmap.compress() mengembalikan false.")
                }
            }

            // 4. Pertahankan metadata EXIF (tanggal, GPS, orientasi)
            // BitmapFactory tidak otomatis merotasi bitmap, jadi orientasi asli dipertahankan.
            MetadataHelper.copyExifMetadata(
                context = context,
                sourceUri = item.uri,
                targetFile = tempOutput,
                resetOrientation = false
            )

            // 5. Validasi ukuran: Jika hasil >= asli, batalkan & hapus file sementara
            val compressedSize = tempOutput.length()
            if (compressedSize <= 0L || compressedSize >= item.sizeBytes) {
                tempOutput.delete()
                return@withContext CompressionResult(
                    item = item,
                    stagingFilePath = null,
                    originalSizeBytes = item.sizeBytes,
                    compressedSizeBytes = item.sizeBytes,
                    status = CompressionStatus.SKIPPED_LARGER,
                    errorMessage = "Hasil kompresi tidak lebih kecil dari file asli."
                )
            }

            CompressionResult(
                item = item,
                stagingFilePath = tempOutput.absolutePath,
                originalSizeBytes = item.sizeBytes,
                compressedSizeBytes = compressedSize,
                status = CompressionStatus.READY_FOR_REVIEW
            )
        } catch (e: OutOfMemoryError) {
            tempOutput?.delete()
            failResult(item, "Memori tidak cukup untuk memproses gambar beresolusi sangat tinggi.")
        } catch (e: Exception) {
            tempOutput?.delete()
            failResult(item, e.localizedMessage ?: "Kesalahan tidak diketahui saat kompresi gambar.")
        } finally {
            bitmap?.recycle()
        }
    }

    @Suppress("DEPRECATION")
    private fun selectWebpFormat(useLossless: Boolean): Bitmap.CompressFormat {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (useLossless) Bitmap.CompressFormat.WEBP_LOSSLESS
            else Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            Bitmap.CompressFormat.WEBP
        }
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDimension: Int): Int {
        var inSampleSize = 1
        var longest = maxOf(width, height)
        while (longest / inSampleSize > maxDimension) {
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
}

package com.dslim.storageslimmer.domain.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.dslim.storageslimmer.domain.model.CompressionMode
import com.dslim.storageslimmer.domain.model.CompressionResult
import com.dslim.storageslimmer.domain.model.CompressionStatus
import com.dslim.storageslimmer.domain.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

/**
 * Engine kompresi PDF lokal tanpa library eksternal (0 dependensi tambahan).
 * Menggunakan Android Native `PdfRenderer` + `PdfDocument`.
 *
 * Sangat efektif untuk:
 * - PDF hasil scan kamera / foto dokumen
 * - PDF presentasi / brosur berat berisi banyak gambar
 *
 * Catatan penting (transparan):
 * - Pendekatan native ini merasterisasi halaman menjadi gambar JPEG sebelum menulis ulang PDF,
 *   sehingga teks di dalam PDF hasil kompresi tidak lagi dapat diseleksi (flatten).
 * - Untuk PDF murni teks/vektor yang sudah kecil, validasi `compressedSize >= originalSize`
 *   akan otomatis membatalkan hasil dan mempertahankan file asli.
 * - Jika di masa depan ingin menjaga teks PDF tetap searchable, pertimbangkan library
 *   PDFBox-Android / Pdfium / MuPDF (native C++).
 */
class PdfCompressor(private val context: Context) {

    suspend fun compress(
        item: MediaItem,
        mode: CompressionMode,
        stagingDir: File,
        onProgress: (Int) -> Unit = {}
    ): CompressionResult = withContext(Dispatchers.IO) {
        var pfd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        var outputDoc: PdfDocument? = null
        var tempOutput: File? = null

        try {
            if (!stagingDir.exists()) stagingDir.mkdirs()

            // 1. Pengaman Dokumen Hukum / e-Meterai: Deteksi tanda tangan digital PDF
            if (hasDigitalSignature(item.uri)) {
                return@withContext CompressionResult(
                    item = item,
                    stagingFilePath = null,
                    originalSizeBytes = item.sizeBytes,
                    compressedSizeBytes = item.sizeBytes,
                    status = CompressionStatus.SKIPPED_LARGER,
                    errorMessage = "PDF dilewati karena terdeteksi tanda tangan digital / e-Meterai (/Sig atau /ByteRange)."
                )
            }

            // 2. Opsional: Coba optimasi lossless via qpdf native jika tersedia (teks tetap searchable!)
            val qpdfResult = QpdfLosslessOptimizer.tryOptimizeLossless(context, item, stagingDir)
            if (qpdfResult != null) {
                return@withContext qpdfResult
            }

            pfd = context.contentResolver.openFileDescriptor(item.uri, "r")
                ?: return@withContext failResult(item, "Gagal membuka file PDF.")

            renderer = PdfRenderer(pfd)
            val pageCount = renderer.pageCount
            if (pageCount <= 0) {
                return@withContext failResult(item, "File PDF tidak memiliki halaman atau rusak.")
            }

            outputDoc = PdfDocument()
            val scaleFactor = mode.pdfDpi / 72f // PDF base unit = 72 DPI

            for (i in 0 until pageCount) {
                val page = renderer.openPage(i)
                val targetWidth = (page.width * scaleFactor).toInt().coerceAtLeast(1)
                val targetHeight = (page.height * scaleFactor).toInt().coerceAtLeast(1)

                val rawBitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(rawBitmap)
                canvas.drawColor(Color.WHITE)
                page.render(rawBitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

                // Re-encode halaman ke JPEG terkompresi agar ukuran PDF turun signifikan
                val jpegBytes = ByteArrayOutputStream().use { baos ->
                    rawBitmap.compress(Bitmap.CompressFormat.JPEG, mode.pdfJpegQuality, baos)
                    baos.toByteArray()
                }
                rawBitmap.recycle()

                val jpegBitmap = BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size)
                val pageInfo = PdfDocument.PageInfo.Builder(page.width, page.height, i + 1).create()
                val outPage = outputDoc.startPage(pageInfo)

                val destRect = android.graphics.Rect(0, 0, page.width, page.height)
                outPage.canvas.drawBitmap(jpegBitmap, null, destRect, null)
                outputDoc.finishPage(outPage)

                jpegBitmap.recycle()
                page.close()

                val pct = (((i + 1).toFloat() / pageCount) * 100).toInt()
                onProgress(pct)
            }

            val outName = MetadataHelper.buildOutputFileName(item.displayName, "pdf")
            tempOutput = File(stagingDir, "${System.nanoTime()}_$outName")

            FileOutputStream(tempOutput).use { out ->
                outputDoc.writeTo(out)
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
                    errorMessage = "PDF hasil kompresi tidak lebih kecil dari file asli (kemungkinan sudah optimal / berbasis vektor)."
                )
            }

            CompressionResult(
                item = item,
                stagingFilePath = tempOutput.absolutePath,
                originalSizeBytes = item.sizeBytes,
                compressedSizeBytes = compressedSize,
                status = CompressionStatus.READY_FOR_REVIEW
            )
        } catch (e: SecurityException) {
            tempOutput?.delete()
            failResult(item, "PDF dilindungi kata sandi atau tidak bisa diakses.")
        } catch (e: OutOfMemoryError) {
            tempOutput?.delete()
            failResult(item, "Memori tidak cukup untuk merender halaman PDF beresolusi tinggi.")
        } catch (e: Exception) {
            tempOutput?.delete()
            failResult(item, e.localizedMessage ?: "Gagal mengompres file PDF.")
        } finally {
            runCatching { outputDoc?.close() }
            runCatching { renderer?.close() }
            runCatching { pfd?.close() }
        }
    }

    /**
     * Memindai struktur byte PDF secara streaming (tanpa memuat seluruh file ke RAM)
     * untuk mendeteksi tanda tangan digital / e-Meterai / e-Sertifikat.
     * Menjaga jendela overlap agar marker yang terpotong batas buffer tetap tertangkap.
     */
    private fun hasDigitalSignature(uri: android.net.Uri): Boolean {
        val markers = listOf(
            "/ByteRange",
            "/Type /Sig",
            "/Type/Sig",
            "/FT /Sig",
            "/FT/Sig",
            "/adbe.pkcs7",
            "/ETSI.CAdES",
            "/DocMDP"
        )
        val buffer = ByteArray(64 * 1024)
        var tail = ""

        return try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                var bytesRead: Int
                while (input.read(buffer).also { bytesRead = it } != -1) {
                    val chunk = tail + String(buffer, 0, bytesRead, Charsets.ISO_8859_1)
                    if (markers.any { chunk.contains(it) }) {
                        return@use true
                    }
                    tail = if (chunk.length > 64) chunk.takeLast(64) else chunk
                }
                false
            } ?: false
        } catch (_: Exception) {
            false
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

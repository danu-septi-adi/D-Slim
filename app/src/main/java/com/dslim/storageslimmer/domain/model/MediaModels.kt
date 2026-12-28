package com.dslim.storageslimmer.domain.model

import android.net.Uri

enum class MediaType {
    IMAGE,
    VIDEO,
    AUDIO,
    PDF,
    DOCUMENT, // DOCX, XLSX, PPTX, ODT, ODS, ODP, EPUB (ZIP-based containers)
    ARCHIVE,  // ZIP, TXT, CSV, JSON, XML, LOG
    UNSUPPORTED
}

enum class CompressionMode(
    val label: String,
    val description: String,
    val photoWebpQuality: Int,
    val videoMaxHeight: Int,
    val audioBitrateBps: Int,
    val pdfDpi: Int,
    val pdfJpegQuality: Int,
    val docImageQuality: Int,
    val docMaxImageDim: Int,
    val estimatedSavingRatioImage: Double,
    val estimatedSavingRatioVideo: Double,
    val estimatedSavingRatioAudio: Double,
    val estimatedSavingRatioPdf: Double,
    val estimatedSavingRatioDocument: Double,
    val estimatedSavingRatioArchive: Double
) {
    BALANCED(
        label = "Aman / Seimbang",
        description = "Kualitas identik (WebP 84%, HEVC, AAC 128 kbps, PDF 150 DPI, DOCX/PPTX optimasi gambar)",
        photoWebpQuality = 84,
        videoMaxHeight = 2160,
        audioBitrateBps = 128_000,
        pdfDpi = 150,
        pdfJpegQuality = 80,
        docImageQuality = 82,
        docMaxImageDim = 1920,
        estimatedSavingRatioImage = 0.50,
        estimatedSavingRatioVideo = 0.45,
        estimatedSavingRatioAudio = 0.35,
        estimatedSavingRatioPdf = 0.25,
        estimatedSavingRatioDocument = 0.30,
        estimatedSavingRatioArchive = 0.28
    ),
    MAX_SAVER(
        label = "Hemat Maksimal",
        description = "Ukuran sekecil mungkin (WebP 75%, HEVC 1080p, AAC 96 kbps, PDF 110 DPI, gambar dokumen 1280px)",
        photoWebpQuality = 75,
        videoMaxHeight = 1080,
        audioBitrateBps = 96_000,
        pdfDpi = 110,
        pdfJpegQuality = 65,
        docImageQuality = 70,
        docMaxImageDim = 1280,
        estimatedSavingRatioImage = 0.72,
        estimatedSavingRatioVideo = 0.68,
        estimatedSavingRatioAudio = 0.48,
        estimatedSavingRatioPdf = 0.40,
        estimatedSavingRatioDocument = 0.46,
        estimatedSavingRatioArchive = 0.42
    ),
    ULTRA_MAX(
        label = "Ultra Maksimal",
        description = "Ukuran ekstrem (Foto MB ke KB WebP 45%/1280px, Video GB ke MB HEVC 720p, AAC 64 kbps, PDF 80 DPI)",
        photoWebpQuality = 45,
        videoMaxHeight = 720,
        audioBitrateBps = 64_000,
        pdfDpi = 80,
        pdfJpegQuality = 45,
        docImageQuality = 48,
        docMaxImageDim = 800,
        estimatedSavingRatioImage = 0.94,
        estimatedSavingRatioVideo = 0.86,
        estimatedSavingRatioAudio = 0.60,
        estimatedSavingRatioPdf = 0.52,
        estimatedSavingRatioDocument = 0.62,
        estimatedSavingRatioArchive = 0.58
    )
}

enum class CompressionStatus {
    PENDING,
    COMPRESSING,
    READY_FOR_REVIEW, // Berhasil dikompres, ukuran lebih kecil, menunggu konfirmasi user
    SKIPPED_LARGER,   // Hasil >= ukuran asli; file sementara dihapus & asli dipertahankan
    DELETED_ORIGINAL, // User menyetujui penghapusan file asli
    KEPT_ORIGINAL,    // User membatalkan penghapusan file asli
    FAILED
}

data class MediaItem(
    val id: String,
    val uri: Uri,
    val displayName: String,
    val mimeType: String,
    val mediaType: MediaType,
    val sizeBytes: Long,
    val dateTakenMillis: Long? = null,
    val dateModifiedMillis: Long? = null,
    val relativePath: String? = null,
    val isMediaStoreItem: Boolean = false
)

data class CompressionResult(
    val item: MediaItem,
    val stagingFilePath: String? = null,
    val compressedMediaStoreUri: Uri? = null,
    val originalSizeBytes: Long,
    val compressedSizeBytes: Long,
    val status: CompressionStatus,
    val errorMessage: String? = null,
    val timestampMillis: Long = System.currentTimeMillis()
) {
    val savedBytes: Long
        get() = (originalSizeBytes - compressedSizeBytes).coerceAtLeast(0L)

    val savedPercent: Double
        get() = if (originalSizeBytes > 0) {
            (savedBytes.toDouble() / originalSizeBytes.toDouble()) * 100.0
        } else 0.0
}

data class SavingsReport(
    val totalBeforeBytes: Long,
    val totalAfterBytes: Long,
    val processedCount: Int,
    val skippedCount: Int,
    val failedCount: Int
) {
    val savedBytes: Long get() = (totalBeforeBytes - totalAfterBytes).coerceAtLeast(0L)
    val savedPercent: Double
        get() = if (totalBeforeBytes > 0) (savedBytes.toDouble() / totalBeforeBytes) * 100.0 else 0.0
}

package com.dslim.storageslimmer.domain.util

import com.dslim.storageslimmer.domain.model.CompressionMode
import com.dslim.storageslimmer.domain.model.MediaItem
import com.dslim.storageslimmer.domain.model.MediaType
import java.util.Locale
import kotlin.math.pow

object FormatUtils {

    val SUPPORTED_IMAGE_EXTENSIONS = setOf(
        "jpg", "jpeg", "png", "bmp", "webp", "heic", "heif", "avif", "tif", "tiff"
    )

    val SUPPORTED_VIDEO_EXTENSIONS = setOf(
        "mp4", "mov", "mkv", "avi", "3gp", "3gpp", "wmv", "webm", "flv", "m4v", "ts"
    )

    val SUPPORTED_AUDIO_EXTENSIONS = setOf(
        "wav", "flac", "mp3", "aac", "m4a", "ogg", "opus", "wma", "amr", "aiff", "aif"
    )

    val SUPPORTED_PDF_EXTENSIONS = setOf("pdf")

    val SUPPORTED_DOCUMENT_EXTENSIONS = setOf(
        "docx", "xlsx", "pptx", "odt", "ods", "odp", "epub",
        "cbz", "kmz", "ora" // Komik digital, Google Earth, OpenRaster (berbasis ZIP dengan gambar)
    )

    val SUPPORTED_ARCHIVE_EXTENSIONS = setOf(
        "zip", "txt", "csv", "json", "xml", "log",
        "svg", "md", "html", "htm", "sql", "yaml", "yml"
    )

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val digitGroups = (Math.log10(bytes.toDouble()) / Math.log10(1024.0)).toInt()
            .coerceIn(0, units.lastIndex)
        val value = bytes / 1024.0.pow(digitGroups.toDouble())
        return String.format(Locale.US, "%.2f %s", value, units[digitGroups])
    }

    fun formatPercent(percent: Double): String {
        return String.format(Locale.US, "%.1f%%", percent)
    }

    fun detectMediaType(mimeType: String?, fileName: String): MediaType {
        val mime = mimeType?.lowercase(Locale.ROOT).orEmpty()
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return when {
            ext in SUPPORTED_IMAGE_EXTENSIONS ||
                mime.startsWith("image/") && mime != "image/gif" && mime != "image/svg+xml" ->
                MediaType.IMAGE

            ext in SUPPORTED_VIDEO_EXTENSIONS || mime.startsWith("video/") ->
                MediaType.VIDEO

            ext in SUPPORTED_AUDIO_EXTENSIONS || mime.startsWith("audio/") ->
                MediaType.AUDIO

            ext in SUPPORTED_PDF_EXTENSIONS || mime == "application/pdf" ->
                MediaType.PDF

            ext in SUPPORTED_DOCUMENT_EXTENSIONS || mime in setOf(
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                "application/vnd.oasis.opendocument.text",
                "application/vnd.oasis.opendocument.spreadsheet",
                "application/vnd.oasis.opendocument.presentation",
                "application/epub+zip",
                "application/vnd.comicbook+zip",
                "application/x-cbz",
                "application/vnd.google-earth.kmz",
                "image/openraster"
            ) -> MediaType.DOCUMENT

            ext in SUPPORTED_ARCHIVE_EXTENSIONS || mime in setOf(
                "application/zip",
                "application/x-zip-compressed",
                "text/plain",
                "text/csv",
                "text/html",
                "text/markdown",
                "image/svg+xml",
                "application/sql",
                "application/x-sql",
                "application/json",
                "application/xml",
                "text/xml",
                "application/x-yaml",
                "text/yaml"
            ) -> MediaType.ARCHIVE

            else -> MediaType.UNSUPPORTED
        }
    }

    fun estimateSavingsBytes(items: List<MediaItem>, mode: CompressionMode): Long {
        return items.sumOf { item ->
            val ratio = when (item.mediaType) {
                MediaType.IMAGE -> mode.estimatedSavingRatioImage
                MediaType.VIDEO -> mode.estimatedSavingRatioVideo
                MediaType.AUDIO -> mode.estimatedSavingRatioAudio
                MediaType.PDF -> mode.estimatedSavingRatioPdf
                MediaType.DOCUMENT -> mode.estimatedSavingRatioDocument
                MediaType.ARCHIVE -> mode.estimatedSavingRatioArchive
                MediaType.UNSUPPORTED -> 0.0
            }
            (item.sizeBytes * ratio).toLong()
        }
    }

    fun outputExtensionAndMime(item: MediaItem): Pair<String, String> {
        val originalExt = item.displayName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return when (item.mediaType) {
            MediaType.IMAGE -> "webp" to "image/webp"
            MediaType.VIDEO -> "mp4" to "video/mp4"
            MediaType.AUDIO -> "m4a" to "audio/mp4"
            MediaType.PDF -> "pdf" to "application/pdf"
            MediaType.DOCUMENT -> {
                val safeExt = originalExt.ifBlank { "zip" }
                safeExt to (item.mimeType.ifBlank { "application/octet-stream" })
            }
            MediaType.ARCHIVE -> {
                if (originalExt == "zip") "zip" to "application/zip"
                else "zip" to "application/zip"
            }
            MediaType.UNSUPPORTED -> "bin" to "application/octet-stream"
        }
    }
}

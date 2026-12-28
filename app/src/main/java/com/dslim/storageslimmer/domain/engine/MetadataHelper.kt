package com.dslim.storageslimmer.domain.engine

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import com.dslim.storageslimmer.domain.model.MediaItem
import com.dslim.storageslimmer.domain.model.MediaType
import java.io.File
import java.io.FileInputStream
import java.io.IOException

/**
 * Helper untuk menjaga metadata EXIF (tanggal pengambilan, lokasi GPS, orientasi)
 * serta menjaga DATE_TAKEN / DATE_MODIFIED di MediaStore agar urutan galeri tidak berantakan.
 */
object MetadataHelper {

    private val EXIF_TAGS_TO_COPY = listOf(
        // Tanggal & waktu
        ExifInterface.TAG_DATETIME,
        ExifInterface.TAG_DATETIME_ORIGINAL,
        ExifInterface.TAG_DATETIME_DIGITIZED,
        ExifInterface.TAG_SUBSEC_TIME,
        ExifInterface.TAG_SUBSEC_TIME_ORIGINAL,
        ExifInterface.TAG_SUBSEC_TIME_DIGITIZED,
        ExifInterface.TAG_OFFSET_TIME,
        ExifInterface.TAG_OFFSET_TIME_ORIGINAL,
        // Orientasi & dimensi
        ExifInterface.TAG_ORIENTATION,
        // GPS / Lokasi
        ExifInterface.TAG_GPS_LATITUDE,
        ExifInterface.TAG_GPS_LATITUDE_REF,
        ExifInterface.TAG_GPS_LONGITUDE,
        ExifInterface.TAG_GPS_LONGITUDE_REF,
        ExifInterface.TAG_GPS_ALTITUDE,
        ExifInterface.TAG_GPS_ALTITUDE_REF,
        ExifInterface.TAG_GPS_TIMESTAMP,
        ExifInterface.TAG_GPS_DATESTAMP,
        ExifInterface.TAG_GPS_PROCESSING_METHOD,
        // Kamera
        ExifInterface.TAG_MAKE,
        ExifInterface.TAG_MODEL,
        ExifInterface.TAG_F_NUMBER,
        ExifInterface.TAG_EXPOSURE_TIME,
        ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY,
        ExifInterface.TAG_FOCAL_LENGTH,
        ExifInterface.TAG_WHITE_BALANCE,
        ExifInterface.TAG_FLASH,
        ExifInterface.TAG_COLOR_SPACE,
        ExifInterface.TAG_IMAGE_DESCRIPTION
    )

    /**
     * Menyalin tag EXIF penting dari file sumber (Uri) ke file hasil kompresi di staging.
     * Catatan: Jika orientasi sudah di-bake ke bitmap, panggil resetOrientation = true.
     */
    fun copyExifMetadata(
        context: Context,
        sourceUri: Uri,
        targetFile: File,
        resetOrientation: Boolean = false
    ) {
        try {
            val safeSourceUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                try {
                    MediaStore.setRequireOriginal(sourceUri)
                } catch (_: UnsupportedOperationException) {
                    sourceUri
                } catch (_: SecurityException) {
                    sourceUri
                }
            } else {
                sourceUri
            }

            context.contentResolver.openInputStream(safeSourceUri)?.use { input ->
                val srcExif = ExifInterface(input)
                val dstExif = ExifInterface(targetFile.absolutePath)

                for (tag in EXIF_TAGS_TO_COPY) {
                    if (resetOrientation && tag == ExifInterface.TAG_ORIENTATION) {
                        dstExif.setAttribute(
                            ExifInterface.TAG_ORIENTATION,
                            ExifInterface.ORIENTATION_NORMAL.toString()
                        )
                        continue
                    }
                    val value = srcExif.getAttribute(tag)
                    if (value != null) {
                        dstExif.setAttribute(tag, value)
                    }
                }
                dstExif.saveAttributes()
            }
        } catch (e: IOException) {
            // Non-fatal: kompresi tetap valid meski format sumber tidak memiliki EXIF (mis. BMP)
            e.printStackTrace()
        } catch (e: SecurityException) {
            e.printStackTrace()
        }
    }

    /**
     * Mempublikasikan file terverifikasi dari staging ke MediaStore dengan tetap
     * mempertahankan DATE_TAKEN dan DATE_MODIFIED agar urutan galeri tidak berubah.
     */
    fun publishToMediaStore(
        context: Context,
        originalItem: MediaItem,
        stagingFile: File,
        outputDisplayName: String,
        outputMimeType: String
    ): Uri? {
        val resolver = context.contentResolver
        val nowSeconds = System.currentTimeMillis() / 1000L
        val dateTaken = originalItem.dateTakenMillis ?: originalItem.dateModifiedMillis ?: System.currentTimeMillis()
        val dateModifiedSec = (originalItem.dateModifiedMillis?.div(1000L)) ?: nowSeconds

        val collectionUri: Uri
        val relativeDir: String
        when (originalItem.mediaType) {
            MediaType.IMAGE -> {
                collectionUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                relativeDir = originalItem.relativePath ?: "${Environment.DIRECTORY_PICTURES}/StorageSlimmer/"
            }
            MediaType.VIDEO -> {
                collectionUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                relativeDir = originalItem.relativePath ?: "${Environment.DIRECTORY_MOVIES}/StorageSlimmer/"
            }
            MediaType.AUDIO -> {
                collectionUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                relativeDir = originalItem.relativePath ?: "${Environment.DIRECTORY_MUSIC}/StorageSlimmer/"
            }
            MediaType.PDF, MediaType.DOCUMENT, MediaType.ARCHIVE -> {
                collectionUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Files.getContentUri("external")
                }
                relativeDir = originalItem.relativePath ?: "${Environment.DIRECTORY_DOWNLOADS}/StorageSlimmer/"
            }
            MediaType.UNSUPPORTED -> return null
        }

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, outputDisplayName)
            put(MediaStore.MediaColumns.MIME_TYPE, outputMimeType)
            put(MediaStore.MediaColumns.DATE_MODIFIED, dateModifiedSec)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.DATE_TAKEN, dateTaken)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativeDir)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }

        val targetUri = resolver.insert(collectionUri, values) ?: return null
        return try {
            resolver.openOutputStream(targetUri)?.use { out ->
                FileInputStream(stagingFile).use { input ->
                    input.copyTo(out)
                }
            } ?: throw IOException("Gagal membuka output stream MediaStore.")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(targetUri, values, null, null)
            }
            targetUri
        } catch (e: Exception) {
            resolver.delete(targetUri, null, null)
            null
        }
    }

    /**
     * Membuat nama file baru dengan ekstensi target, mis. "IMG_001.jpg" -> "IMG_001_slim.webp"
     */
    fun buildOutputFileName(originalName: String, newExtension: String): String {
        val baseName = originalName.substringBeforeLast('.', originalName)
        return "${baseName}_slim.$newExtension"
    }
}

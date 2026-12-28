package com.dslim.storageslimmer.domain.engine

import android.content.Context
import android.net.Uri
import com.dslim.storageslimmer.domain.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest

data class DuplicateGroup(
    val sha256: String,
    val fileSizeBytes: Long,
    val items: List<MediaItem>
) {
    /** Ruang yang bisa dihemat jika 1 salinan disimpan & sisanya dihapus. */
    val reclaimableBytes: Long
        get() = (items.size - 1).coerceAtLeast(0) * fileSizeBytes
}

/**
 * Pencari file duplikat cepat & hemat I/O (2-tahap):
 * 1. Kelompokkan file dengan ukuran byte (`sizeBytes`) yang identik persis.
 * 2. Hitung partial hash (64 KB pertama) untuk mengeliminasi file yang berbeda cepat.
 * 3. Hitung full SHA-256 hanya pada kandidat yang lolos tahap 2.
 *
 * Risiko kehilangan kualitas: 0% (hanya mendeteksi file yang 100% bit-identik).
 */
class DuplicateFinder(private val context: Context) {

    suspend fun findDuplicates(
        items: List<MediaItem>,
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ): List<DuplicateGroup> = withContext(Dispatchers.IO) {
        // Tahap 1: Filter berdasarkan ukuran file identik
        val sizeCandidates = items
            .filter { it.sizeBytes > 0L }
            .groupBy { it.sizeBytes }
            .values
            .filter { it.size >= 2 }

        if (sizeCandidates.isEmpty()) return@withContext emptyList()

        // Tahap 2: Partial hash (64 KB pertama)
        val totalToScan = sizeCandidates.sumOf { it.size }
        var scanned = 0
        val partialGroups = mutableListOf<List<MediaItem>>()

        for (group in sizeCandidates) {
            val byPrefix = group.groupBy { item ->
                scanned++
                onProgress(scanned, totalToScan)
                computeHash(item.uri, maxBytes = PREFIX_HASH_BYTES)
            }
            byPrefix.forEach { (hash, list) ->
                if (hash != null && list.size >= 2) {
                    partialGroups += list
                }
            }
        }

        // Tahap 3: Full SHA-256 untuk verifikasi bit-identik
        val result = mutableListOf<DuplicateGroup>()
        for (group in partialGroups) {
            val byFullHash = group.groupBy { item ->
                computeHash(item.uri, maxBytes = Long.MAX_VALUE)
            }
            byFullHash.forEach { (sha256, dupList) ->
                if (sha256 != null && dupList.size >= 2) {
                    // Urutkan agar file tertua berada di posisi pertama (yang dipertahankan)
                    val sorted = dupList.sortedBy { it.dateModifiedMillis ?: Long.MAX_VALUE }
                    result += DuplicateGroup(
                        sha256 = sha256,
                        fileSizeBytes = sorted.first().sizeBytes,
                        items = sorted
                    )
                }
            }
        }

        result.sortedByDescending { it.reclaimableBytes }
    }

    private fun computeHash(uri: Uri, maxBytes: Long): String? {
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(64 * 1024)
            var remaining = maxBytes

            context.contentResolver.openInputStream(uri)?.use { input ->
                while (remaining > 0L) {
                    val toRead = minOf(buffer.size.toLong(), remaining).toInt()
                    val read = input.read(buffer, 0, toRead)
                    if (read == -1) break
                    digest.update(buffer, 0, read)
                    remaining -= read
                }
            } ?: return null

            digest.digest().joinToString("") { "%02x".format(it) }
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private const val PREFIX_HASH_BYTES = 64L * 1024L
    }
}

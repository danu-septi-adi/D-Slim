package com.dslim.storageslimmer.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.result.IntentSenderRequest
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.dslim.storageslimmer.data.local.AppDatabase
import com.dslim.storageslimmer.data.local.CompressionHistoryEntity
import com.dslim.storageslimmer.data.repository.MediaScannerRepository
import com.dslim.storageslimmer.domain.engine.DuplicateFinder
import com.dslim.storageslimmer.domain.engine.DuplicateGroup
import com.dslim.storageslimmer.domain.model.CompressionMode
import com.dslim.storageslimmer.domain.model.CompressionStatus
import com.dslim.storageslimmer.domain.model.MediaItem
import com.dslim.storageslimmer.domain.model.SavingsReport
import com.dslim.storageslimmer.domain.util.FormatUtils
import com.dslim.storageslimmer.worker.CompressionWorker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class DashboardUiState(
    val selectedItems: List<MediaItem> = emptyList(),
    val mode: CompressionMode = CompressionMode.BALANCED,
    val isScanning: Boolean = false,
    val scannedFoundCount: Int = 0,
    val isScanningDuplicates: Boolean = false,
    val duplicateGroups: List<DuplicateGroup> = emptyList(),
    val isCompressing: Boolean = false,
    val progressCurrent: Int = 0,
    val progressTotal: Int = 0,
    val progressFilePercent: Int = 0,
    val currentFileName: String = "",
    val lastReport: SavingsReport? = null,
    val message: String? = null
) {
    val totalSelectedBytes: Long get() = selectedItems.sumOf { it.sizeBytes }
    val estimatedSavingsBytes: Long get() = FormatUtils.estimateSavingsBytes(selectedItems, mode)
    val estimatedAfterBytes: Long get() = (totalSelectedBytes - estimatedSavingsBytes).coerceAtLeast(0L)
    val totalDuplicateReclaimableBytes: Long get() = duplicateGroups.sumOf { it.reclaimableBytes }
}

class StorageSlimmerViewModel(application: Application) : AndroidViewModel(application) {

    private val scanner = MediaScannerRepository(application)
    private val duplicateFinder = DuplicateFinder(application)
    private val historyDao = AppDatabase.getInstance(application).historyDao()
    private val workManager = WorkManager.getInstance(application)

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    val pendingReviewItems: StateFlow<List<CompressionHistoryEntity>> =
        historyDao.observePendingReview()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var activeWorkId: UUID? = null

    fun setCompressionMode(mode: CompressionMode) {
        _uiState.update { it.copy(mode = mode) }
    }

    fun onFolderSelected(treeUri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true, scannedFoundCount = 0, message = null) }
            val items = scanner.scanFolderTree(treeUri) { found ->
                _uiState.update { it.copy(scannedFoundCount = found) }
            }
            _uiState.update {
                it.copy(
                    selectedItems = items,
                    isScanning = false,
                    scannedFoundCount = items.size,
                    message = if (items.isEmpty()) "Tidak ditemukan file media yang didukung." else null
                )
            }
        }
    }

    fun onMediaPicked(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true, message = null) }
            val items = scanner.resolvePickedUris(uris)
            _uiState.update {
                it.copy(
                    selectedItems = items,
                    isScanning = false,
                    message = if (items.isEmpty()) "File yang dipilih tidak didukung." else null
                )
            }
        }
    }

    fun clearSelection() {
        _uiState.update {
            it.copy(
                selectedItems = emptyList(),
                duplicateGroups = emptyList(),
                lastReport = null,
                message = null
            )
        }
    }

    fun scanDuplicates() {
        val current = _uiState.value
        if (current.selectedItems.size < 2 || current.isScanningDuplicates) return

        viewModelScope.launch {
            _uiState.update { it.copy(isScanningDuplicates = true, message = null) }
            val groups = duplicateFinder.findDuplicates(current.selectedItems)
            _uiState.update {
                it.copy(
                    isScanningDuplicates = false,
                    duplicateGroups = groups,
                    message = if (groups.isEmpty()) {
                        "Tidak ditemukan file duplikat identik (SHA-256)."
                    } else {
                        val total = groups.sumOf { g -> g.reclaimableBytes }
                        "Ditemukan ${groups.size} grup duplikat • potensi hemat ${FormatUtils.formatBytes(total)}."
                    }
                )
            }
        }
    }

    /**
     * Menghapus salinan duplikat secara aman dengan selalu menyimpan file tertua (index 0)
     * di setiap grup. Untuk MediaStore Android 11+, mengembalikan IntentSenderRequest.
     */
    fun buildDuplicateDeleteRequest(): IntentSenderRequest? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val dupUris = _uiState.value.duplicateGroups
            .flatMap { it.items.drop(1) } // Selalu pertahankan file tertua (index 0)
            .filter { it.isMediaStoreItem }
            .map { it.uri }
        if (dupUris.isEmpty()) return null

        val pendingIntent = MediaStore.createDeleteRequest(
            getApplication<Application>().contentResolver,
            dupUris
        )
        return IntentSenderRequest.Builder(pendingIntent.intentSender).build()
    }

    fun clearDuplicatesAfterDelete() {
        _uiState.update {
            it.copy(
                duplicateGroups = emptyList(),
                message = "File duplikat telah dihapus dengan aman (1 salinan asli dipertahankan)."
            )
        }
    }

    fun startCompression() {
        val current = _uiState.value
        if (current.selectedItems.isEmpty() || current.isCompressing) return

        val workId = CompressionWorker.enqueue(
            context = getApplication(),
            uris = current.selectedItems.map { it.uri },
            mode = current.mode
        )
        activeWorkId = workId
        _uiState.update {
            it.copy(
                isCompressing = true,
                progressCurrent = 0,
                progressTotal = current.selectedItems.size,
                currentFileName = "Memulai worker...",
                lastReport = null
            )
        }

        viewModelScope.launch {
            workManager.getWorkInfoByIdFlow(workId).collect { info ->
                if (info == null) return@collect
                when (info.state) {
                    WorkInfo.State.RUNNING -> {
                        val curr = info.progress.getInt(CompressionWorker.KEY_PROGRESS_CURRENT, 0)
                        val total = info.progress.getInt(CompressionWorker.KEY_PROGRESS_TOTAL, current.selectedItems.size)
                        val filePct = info.progress.getInt(CompressionWorker.KEY_PROGRESS_FILE_PCT, 0)
                        val name = info.progress.getString(CompressionWorker.KEY_PROGRESS_NAME).orEmpty()
                        _uiState.update {
                            it.copy(
                                isCompressing = true,
                                progressCurrent = curr,
                                progressTotal = total,
                                progressFilePercent = filePct,
                                currentFileName = name
                            )
                        }
                    }

                    WorkInfo.State.SUCCEEDED -> {
                        val before = info.outputData.getLong(CompressionWorker.KEY_TOTAL_BEFORE, 0L)
                        val after = info.outputData.getLong(CompressionWorker.KEY_TOTAL_AFTER, 0L)
                        val processed = info.outputData.getInt(CompressionWorker.KEY_PROCESSED_COUNT, 0)
                        val skipped = info.outputData.getInt(CompressionWorker.KEY_SKIPPED_COUNT, 0)
                        val failed = info.outputData.getInt(CompressionWorker.KEY_FAILED_COUNT, 0)
                        _uiState.update {
                            it.copy(
                                isCompressing = false,
                                progressCurrent = it.progressTotal,
                                lastReport = SavingsReport(
                                    totalBeforeBytes = before,
                                    totalAfterBytes = after,
                                    processedCount = processed,
                                    skippedCount = skipped,
                                    failedCount = failed
                                )
                            )
                        }
                    }

                    WorkInfo.State.FAILED, WorkInfo.State.CANCELLED -> {
                        _uiState.update {
                            it.copy(
                                isCompressing = false,
                                message = "Proses kompresi dihentikan atau gagal."
                            )
                        }
                    }

                    else -> Unit
                }
            }
        }
    }

    /**
     * Membuat IntentSenderRequest untuk penghapusan aman (Android 11+ MediaStore Trash / Delete API).
     * Untuk URI non-MediaStore (SAF), penghapusan dilakukan via DocumentFile.delete().
     */
    fun buildDeleteRequest(entities: List<CompressionHistoryEntity>): IntentSenderRequest? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val mediaStoreUris = entities
            .filter { it.isMediaStoreItem }
            .map { Uri.parse(it.originalUri) }
        if (mediaStoreUris.isEmpty()) return null

        val pendingIntent = MediaStore.createDeleteRequest(
            getApplication<Application>().contentResolver,
            mediaStoreUris
        )
        return IntentSenderRequest.Builder(pendingIntent.intentSender).build()
    }

    fun markOriginalsDeleted(entities: List<CompressionHistoryEntity>) {
        viewModelScope.launch {
            entities.forEach { entity ->
                historyDao.updateStatus(
                    id = entity.id,
                    status = CompressionStatus.DELETED_ORIGINAL.name,
                    publishedUri = entity.compressedMediaStoreUri
                )
            }
            _uiState.update { it.copy(message = "${entities.size} file asli berhasil dihapus dengan aman.") }
        }
    }

    fun keepOriginal(entity: CompressionHistoryEntity) {
        viewModelScope.launch {
            historyDao.updateStatus(
                id = entity.id,
                status = CompressionStatus.KEPT_ORIGINAL.name,
                publishedUri = entity.compressedMediaStoreUri
            )
        }
    }
}

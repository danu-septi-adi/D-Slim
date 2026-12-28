package com.dslim.storageslimmer

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dslim.storageslimmer.data.local.CompressionHistoryEntity
import com.dslim.storageslimmer.data.local.OnboardingPreferences
import com.dslim.storageslimmer.ui.screen.DashboardScreen
import com.dslim.storageslimmer.ui.screen.DisclaimerSlidesScreen
import com.dslim.storageslimmer.ui.screen.ReviewScreen
import com.dslim.storageslimmer.ui.theme.StorageSlimmerTheme
import com.dslim.storageslimmer.ui.viewmodel.StorageSlimmerViewModel

private enum class AppStep {
    DISCLAIMER,
    MAIN
}

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        enterImmersiveFullscreen()
        val onboardingPrefs = OnboardingPreferences(this)

        setContent {
            // Use cohesive dark studio theme matching the Lightroom-style disclaimer & D-Slim logo
            StorageSlimmerTheme(darkTheme = true) {
                var currentStep by remember {
                    mutableStateOf(
                        if (!onboardingPrefs.disclaimerAccepted) AppStep.DISCLAIMER else AppStep.MAIN
                    )
                }
                var showInteractiveTutorial by remember {
                    mutableStateOf(!onboardingPrefs.tutorialCompleted)
                }

                // Launcher izin runtime — baru dipanggil SETELAH user menyetujui Disclaimer
                val permissionsLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) {
                    currentStep = AppStep.MAIN
                    showInteractiveTutorial = !onboardingPrefs.tutorialCompleted
                }

                when (currentStep) {
                    AppStep.DISCLAIMER -> {
                        DisclaimerSlidesScreen(
                            onAccepted = {
                                onboardingPrefs.disclaimerAccepted = true
                                permissionsLauncher.launch(buildRequiredPermissions())
                            }
                        )
                    }

                    AppStep.MAIN -> {
                        MainAppContent(
                            showInteractiveTutorial = showInteractiveTutorial,
                            onDismissTutorial = {
                                onboardingPrefs.tutorialCompleted = true
                                showInteractiveTutorial = false
                            },
                            onOpenTutorial = {
                                showInteractiveTutorial = true
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) enterImmersiveFullscreen()
    }

    private fun enterImmersiveFullscreen() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun buildRequiredPermissions(): Array<String> {
        val permissions = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions += Manifest.permission.POST_NOTIFICATIONS
            permissions += Manifest.permission.READ_MEDIA_IMAGES
            permissions += Manifest.permission.READ_MEDIA_VIDEO
            permissions += Manifest.permission.READ_MEDIA_AUDIO
        } else {
            permissions += Manifest.permission.READ_EXTERNAL_STORAGE
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            permissions += Manifest.permission.ACCESS_MEDIA_LOCATION
        }
        return permissions.toTypedArray()
    }
}

@androidx.compose.runtime.Composable
private fun MainAppContent(
    showInteractiveTutorial: Boolean,
    onDismissTutorial: () -> Unit,
    onOpenTutorial: () -> Unit
) {
    val vm: StorageSlimmerViewModel = viewModel()
    val uiState by vm.uiState.collectAsState()
    val pendingReview by vm.pendingReviewItems.collectAsState()
    val context = LocalContext.current

    var showReview by remember { mutableStateOf(false) }
    var pendingDeletionBatch by remember { mutableStateOf<List<CompressionHistoryEntity>>(emptyList()) }
    var isDuplicateDeleteMode by remember { mutableStateOf(false) }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            context.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
            vm.onFolderSelected(treeUri)
        }
    }

    val visualMediaLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 100)
    ) { uris ->
        if (uris.isNotEmpty()) {
            vm.onMediaPicked(uris)
        }
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            vm.onMediaPicked(uris)
        }
    }

    val deleteRequestLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            if (isDuplicateDeleteMode) {
                vm.clearDuplicatesAfterDelete()
            } else if (pendingDeletionBatch.isNotEmpty()) {
                vm.markOriginalsDeleted(pendingDeletionBatch)
            }
        }
        pendingDeletionBatch = emptyList()
        isDuplicateDeleteMode = false
    }

    val triggerSafeDelete: (List<CompressionHistoryEntity>) -> Unit = { targets ->
        val request = vm.buildDeleteRequest(targets)
        if (request != null) {
            pendingDeletionBatch = targets
            deleteRequestLauncher.launch(request)
        } else {
            vm.markOriginalsDeleted(targets)
        }
    }

    if (showReview) {
        ReviewScreen(
            items = pendingReview,
            onBack = { showReview = false },
            onApproveDelete = { item -> triggerSafeDelete(listOf(item)) },
            onKeepOriginal = { item -> vm.keepOriginal(item) },
            onApproveDeleteAll = { list -> triggerSafeDelete(list) }
        )
    } else {
        DashboardScreen(
            uiState = uiState,
            pendingReviewCount = pendingReview.size,
            showInteractiveTutorial = showInteractiveTutorial,
            onDismissTutorial = onDismissTutorial,
            onScanFolderClick = { folderPickerLauncher.launch(null) },
            onPickMediaClick = {
                visualMediaLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                )
            },
            onPickDocumentsClick = {
                documentPickerLauncher.launch(
                    arrayOf(
                        "application/pdf",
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
                        "image/openraster",
                        "image/svg+xml",
                        "application/zip",
                        "audio/*",
                        "text/*",
                        "application/json",
                        "application/xml",
                        "application/sql",
                        "application/x-yaml"
                    )
                )
            },
            onScanDuplicatesClick = vm::scanDuplicates,
            onDeleteDuplicatesClick = {
                val req = vm.buildDuplicateDeleteRequest()
                if (req != null) {
                    isDuplicateDeleteMode = true
                    deleteRequestLauncher.launch(req)
                } else {
                    vm.clearDuplicatesAfterDelete()
                }
            },
            onModeChange = vm::setCompressionMode,
            onStartCompression = vm::startCompression,
            onOpenReview = { showReview = true },
            onOpenTutorial = onOpenTutorial
        )
    }
}

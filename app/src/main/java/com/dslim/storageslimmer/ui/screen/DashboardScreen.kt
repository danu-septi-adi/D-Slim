package com.dslim.storageslimmer.ui.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateRectAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FileCopy
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dslim.storageslimmer.BuildConfig
import com.dslim.storageslimmer.R
import com.dslim.storageslimmer.domain.model.CompressionMode
import com.dslim.storageslimmer.domain.updater.GitHubUpdater
import com.dslim.storageslimmer.domain.updater.ReleaseInfo
import com.dslim.storageslimmer.domain.util.FormatUtils
import com.dslim.storageslimmer.ui.viewmodel.DashboardUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val ButtonShape = RoundedCornerShape(14.dp)
private val CardShape = RoundedCornerShape(22.dp)
private val PrimaryButtonHeight = 52.dp
private val SecondaryButtonHeight = 48.dp

private val GlassCardColor = Color(0xFF1E1A18).copy(alpha = 0.88f)
private val GlassBorderColor = Color.White.copy(alpha = 0.12f)
private val BrandOrange = Color(0xFFE85D04)
private val BrandOrangeBright = Color(0xFFFF8826)
private val BrandPeach = Color(0xFFFFE5D0)

private data class CoachStep(
    val titleRes: Int,
    val descRes: Int
)

private val coachSteps = listOf(
    CoachStep(R.string.tut_1_title, R.string.tut_1_desc),
    CoachStep(R.string.tut_2_title, R.string.tut_2_desc),
    CoachStep(R.string.tut_3_title, R.string.tut_3_desc),
    CoachStep(R.string.tut_4_title, R.string.tut_4_desc)
)

@Composable
fun DashboardScreen(
    uiState: DashboardUiState,
    pendingReviewCount: Int,
    showInteractiveTutorial: Boolean = false,
    onDismissTutorial: () -> Unit = {},
    onScanFolderClick: () -> Unit,
    onPickMediaClick: () -> Unit,
    onPickDocumentsClick: () -> Unit,
    onScanDuplicatesClick: () -> Unit,
    onDeleteDuplicatesClick: () -> Unit,
    onModeChange: (CompressionMode) -> Unit,
    onStartCompression: () -> Unit,
    onOpenReview: () -> Unit,
    onOpenTutorial: () -> Unit
) {
    val scrollState = rememberScrollState()
    var tutorialStep by remember(showInteractiveTutorial) { mutableIntStateOf(0) }
    val targetBounds = remember { mutableStateMapOf<Int, Rect>() }
    var rootHeightPx by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var isCheckingUpdate by remember { mutableStateOf(false) }
    var isDownloadingUpdate by remember { mutableStateOf(false) }
    var downloadPercent by remember { mutableIntStateOf(0) }
    var availableRelease by remember { mutableStateOf<ReleaseInfo?>(null) }
    var updateStatusMessage by remember { mutableStateOf<String?>(null) }

    // Auto-scroll smoothly whenever the spotlight step changes so the target is NEVER cut off
    LaunchedEffect(showInteractiveTutorial, tutorialStep) {
        if (!showInteractiveTutorial) return@LaunchedEffect
        delay(80) // allow conditional cards (e.g. step 2 estimate card) to compose & lay out
        when (tutorialStep) {
            0 -> scrollState.animateScrollTo(0, tween(420, easing = FastOutSlowInEasing))
            1 -> scrollState.animateScrollTo((scrollState.maxValue * 0.22f).toInt(), tween(420, easing = FastOutSlowInEasing))
            2, 3 -> scrollState.animateScrollTo(scrollState.maxValue, tween(420, easing = FastOutSlowInEasing))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                rootHeightPx = coords.size.height.toFloat()
            }
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF1A1410),
                        Color(0xFF12100F),
                        Color(0xFF0C0B0A)
                    )
                )
            )
    ) {
        // Subtle ambient warm studio glow behind top hero banner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFE85D04).copy(alpha = 0.22f),
                            Color.Transparent
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Spacer(Modifier.height(10.dp))

            // Hero Header Card (Dark Studio Glass + D-Slim Brand Mark)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = CardShape,
                color = Color.Transparent,
                border = BorderStroke(1.dp, BrandOrangeBright.copy(alpha = 0.28f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color(0xFF241B16).copy(alpha = 0.94f),
                                    Color(0xFF422310).copy(alpha = 0.92f),
                                    Color(0xFF7A3408).copy(alpha = 0.90f)
                                )
                            )
                        )
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.logo_storage_slimmer),
                            contentDescription = stringResource(R.string.app_name),
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                maxLines = 1
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.hero_subtitle),
                                style = MaterialTheme.typography.labelSmall,
                                color = BrandPeach,
                                maxLines = 2
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // GitHub Repo / Star Button
                        IconButton(
                            onClick = { GitHubUpdater.openRepoInBrowser(context) },
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_github),
                                contentDescription = stringResource(R.string.cd_github_repo),
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        // GitHub Releases Auto-Updater Button
                        IconButton(
                            enabled = !isCheckingUpdate && !isDownloadingUpdate,
                            onClick = {
                                scope.launch {
                                    isCheckingUpdate = true
                                    val result = GitHubUpdater.checkLatestRelease()
                                    isCheckingUpdate = false
                                    result.onSuccess { release ->
                                        if (release.isUpdateAvailable) {
                                            availableRelease = release
                                        } else {
                                            updateStatusMessage = context.getString(
                                                R.string.update_up_to_date,
                                                BuildConfig.VERSION_NAME
                                            )
                                        }
                                    }.onFailure { err ->
                                        updateStatusMessage = context.getString(
                                            R.string.update_error,
                                            err.localizedMessage ?: "Network error"
                                        )
                                    }
                                }
                            },
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                        ) {
                            if (isCheckingUpdate) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = BrandPeach
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.SystemUpdate,
                                    contentDescription = stringResource(R.string.cd_check_update),
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }

                        // Guide / Tutorial Button
                        IconButton(
                            onClick = onOpenTutorial,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                                contentDescription = stringResource(R.string.cd_guide),
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // 1. Choose Files Card (Spotlight Target 0)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { targetBounds[0] = it.boundsInRoot() },
                shape = CardShape,
                color = GlassCardColor,
                border = BorderStroke(1.dp, GlassBorderColor)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SectionHeader(
                        icon = Icons.Default.FolderOpen,
                        title = stringResource(R.string.section_pick_title)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onScanFolderClick,
                            modifier = Modifier
                                .weight(1f)
                                .height(PrimaryButtonHeight),
                            shape = ButtonShape,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            enabled = !uiState.isCompressing && !showInteractiveTutorial
                        ) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.btn_pick_folder),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Button(
                            onClick = onPickMediaClick,
                            modifier = Modifier
                                .weight(1f)
                                .height(PrimaryButtonHeight),
                            shape = ButtonShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BrandOrange,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            enabled = !uiState.isCompressing && !showInteractiveTutorial
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.btn_pick_media),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onPickDocumentsClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(SecondaryButtonHeight),
                        shape = ButtonShape,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.20f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White.copy(alpha = 0.92f)),
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        enabled = !uiState.isCompressing && !showInteractiveTutorial
                    ) {
                        Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.btn_pick_docs),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Surface(
                        color = Color.White.copy(alpha = 0.06f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.supported_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.68f),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            textAlign = TextAlign.Center
                        )
                    }

                    if (uiState.isScanning) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.5.dp,
                                color = BrandOrangeBright
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = if (uiState.scannedFoundCount > 0) {
                                    stringResource(R.string.scanning_found, uiState.scannedFoundCount)
                                } else {
                                    stringResource(R.string.scanning_folder)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }

            // 2. Saving Mode Card (Spotlight Target 1)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { targetBounds[1] = it.boundsInRoot() },
                shape = CardShape,
                color = GlassCardColor,
                border = BorderStroke(1.dp, GlassBorderColor)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SectionHeader(
                        icon = Icons.Default.Tune,
                        title = stringResource(R.string.section_mode_title)
                    )

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            listOf(CompressionMode.BALANCED, CompressionMode.MAX_SAVER).forEach { mode ->
                                val selected = uiState.mode == mode
                                val labelRes = if (mode == CompressionMode.BALANCED) {
                                    R.string.mode_balanced_label
                                } else {
                                    R.string.mode_max_label
                                }
                                Surface(
                                    onClick = {
                                        if (!uiState.isCompressing && !showInteractiveTutorial) {
                                            onModeChange(mode)
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp),
                                    shape = ButtonShape,
                                    color = if (selected) BrandOrange.copy(alpha = 0.24f)
                                    else Color.White.copy(alpha = 0.06f),
                                    border = BorderStroke(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) BrandOrangeBright
                                        else Color.White.copy(alpha = 0.14f)
                                    )
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = stringResource(labelRes),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) BrandPeach else Color.White.copy(alpha = 0.85f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }

                        val ultraSelected = uiState.mode == CompressionMode.ULTRA_MAX
                        Surface(
                            onClick = {
                                if (!uiState.isCompressing && !showInteractiveTutorial) {
                                    onModeChange(CompressionMode.ULTRA_MAX)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            shape = ButtonShape,
                            color = if (ultraSelected) BrandOrange.copy(alpha = 0.30f)
                            else Color.White.copy(alpha = 0.06f),
                            border = BorderStroke(
                                width = if (ultraSelected) 1.5.dp else 1.dp,
                                color = if (ultraSelected) BrandOrangeBright
                                else BrandOrangeBright.copy(alpha = 0.28f)
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = BrandOrangeBright,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.mode_ultra_label),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (ultraSelected) BrandPeach else Color.White.copy(alpha = 0.92f),
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Text(
                        text = stringResource(
                            when (uiState.mode) {
                                CompressionMode.BALANCED -> R.string.mode_balanced_desc
                                CompressionMode.MAX_SAVER -> R.string.mode_max_desc
                                CompressionMode.ULTRA_MAX -> R.string.mode_ultra_desc
                            }
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.68f)
                    )
                }
            }

            // 3. Estimate & Duplicate Action Card (Spotlight Target 2)
            if (uiState.selectedItems.isNotEmpty() || (showInteractiveTutorial && tutorialStep == 2)) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { targetBounds[2] = it.boundsInRoot() },
                    shape = CardShape,
                    color = Color(0xFF2B1B12).copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, BrandOrangeBright.copy(alpha = 0.30f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SectionHeader(
                            icon = Icons.Default.AutoAwesome,
                            title = stringResource(R.string.estimate_title),
                            tint = BrandOrangeBright
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            DarkStatColumn(
                                label = stringResource(R.string.stat_file_count),
                                value = "${uiState.selectedItems.size}",
                                modifier = Modifier.weight(1f)
                            )
                            DarkStatColumn(
                                label = stringResource(R.string.stat_initial_size),
                                value = FormatUtils.formatBytes(uiState.totalSelectedBytes),
                                modifier = Modifier.weight(1f)
                            )
                            DarkStatColumn(
                                label = stringResource(R.string.stat_estimated_save),
                                value = "≈ ${FormatUtils.formatBytes(uiState.estimatedSavingsBytes)}",
                                modifier = Modifier.weight(1f),
                                highlight = true
                            )
                        }

                        HorizontalDivider(color = BrandOrangeBright.copy(alpha = 0.20f))

                        Button(
                            onClick = onStartCompression,
                            enabled = !uiState.isCompressing && uiState.selectedItems.isNotEmpty() && !showInteractiveTutorial,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(PrimaryButtonHeight),
                            shape = ButtonShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BrandOrange,
                                contentColor = Color.White
                            )
                        ) {
                            Icon(Icons.Default.Speed, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(
                                    if (uiState.isCompressing) R.string.btn_processing
                                    else R.string.btn_start_compress
                                ),
                                maxLines = 1
                            )
                        }

                        if (uiState.selectedItems.size >= 2 || (showInteractiveTutorial && tutorialStep == 2)) {
                            OutlinedButton(
                                onClick = onScanDuplicatesClick,
                                enabled = !uiState.isCompressing && !uiState.isScanningDuplicates && !showInteractiveTutorial,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(SecondaryButtonHeight),
                                shape = ButtonShape,
                                border = BorderStroke(1.dp, BrandOrangeBright.copy(alpha = 0.50f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = BrandPeach)
                            ) {
                                Icon(Icons.Default.FileCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = stringResource(
                                        if (uiState.isScanningDuplicates) R.string.btn_finding_duplicates
                                        else R.string.btn_find_duplicates
                                    ),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Duplicate Results Card
            if (uiState.duplicateGroups.isNotEmpty()) {
                val extraCount = uiState.duplicateGroups.sumOf { (it.items.size - 1).coerceAtLeast(0) }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = CardShape,
                    color = GlassCardColor,
                    border = BorderStroke(1.dp, BrandOrangeBright.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.duplicates_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        Text(
                            text = stringResource(
                                R.string.duplicates_desc,
                                extraCount,
                                FormatUtils.formatBytes(uiState.totalDuplicateReclaimableBytes)
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                        Button(
                            onClick = onDeleteDuplicatesClick,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(SecondaryButtonHeight),
                            shape = ButtonShape,
                            colors = ButtonDefaults.buttonColors(containerColor = BrandOrange)
                        ) {
                            Text(stringResource(R.string.btn_delete_duplicates))
                        }
                    }
                }
            }

            // Progress Card
            if (uiState.isCompressing) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = CardShape,
                    color = GlassCardColor,
                    border = BorderStroke(1.dp, GlassBorderColor)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val total = uiState.progressTotal.coerceAtLeast(1)
                        val subFraction = (uiState.progressFilePercent.coerceIn(0, 100)) / 100f
                        val progress = ((uiState.progressCurrent.toFloat() + subFraction) / total.toFloat()).coerceIn(0f, 1f)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.progress_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                            Text(
                                text = "${uiState.progressCurrent} / ${uiState.progressTotal}",
                                style = MaterialTheme.typography.labelLarge,
                                color = BrandOrangeBright
                            )
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            color = BrandOrangeBright,
                            trackColor = Color.White.copy(alpha = 0.14f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                        Text(
                            text = uiState.currentFileName,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Report Card
            uiState.lastReport?.let { report ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = CardShape,
                    color = GlassCardColor,
                    border = BorderStroke(1.dp, GlassBorderColor)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.report_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            DarkStatColumn(
                                label = stringResource(R.string.stat_before),
                                value = FormatUtils.formatBytes(report.totalBeforeBytes),
                                modifier = Modifier.weight(1f)
                            )
                            DarkStatColumn(
                                label = stringResource(R.string.stat_after),
                                value = FormatUtils.formatBytes(report.totalAfterBytes),
                                modifier = Modifier.weight(1f)
                            )
                            DarkStatColumn(
                                label = stringResource(R.string.stat_saved),
                                value = FormatUtils.formatPercent(report.savedPercent),
                                modifier = Modifier.weight(1f),
                                highlight = true
                            )
                        }
                        Text(
                            text = stringResource(
                                R.string.report_counts,
                                report.processedCount,
                                report.skippedCount,
                                report.failedCount
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.68f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Review Button (Spotlight Target 3)
            OutlinedButton(
                onClick = onOpenReview,
                enabled = !showInteractiveTutorial,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(PrimaryButtonHeight)
                    .onGloballyPositioned { targetBounds[3] = it.boundsInRoot() },
                shape = ButtonShape,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
            ) {
                Icon(Icons.Default.RateReview, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.btn_review, pendingReviewCount),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            uiState.message?.let { msg ->
                Surface(
                    color = Color.White.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = BrandPeach,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
        }

        // REAL SPOTLIGHT CUTOUT OVERLAY + SMART NON-OVERLAPPING TOOLTIP
        AnimatedVisibility(
            visible = showInteractiveTutorial,
            enter = fadeIn(tween(260)),
            exit = fadeOut(tween(200)),
            modifier = Modifier.fillMaxSize()
        ) {
            val activeRect = targetBounds[tutorialStep] ?: Rect(0f, 0f, 0f, 0f)
            val padPx = with(density) { 8.dp.toPx() }
            val cornerPx = with(density) { 22.dp.toPx() }
            val strokePx = with(density) { 2.5.dp.toPx() }

            val paddedTarget = if (activeRect.width > 0f && activeRect.height > 0f) {
                Rect(
                    left = (activeRect.left - padPx).coerceAtLeast(0f),
                    top = (activeRect.top - padPx).coerceAtLeast(0f),
                    right = activeRect.right + padPx,
                    bottom = activeRect.bottom + padPx
                )
            } else {
                activeRect
            }

            val animatedRect by animateRectAsState(
                targetValue = paddedTarget,
                animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
                label = "spotlight_rect"
            )

            // Automatically dock tooltip OPPOSITE to where the highlighted element sits — NEVER covers it!
            val targetIsInBottomHalf = if (rootHeightPx > 0f && paddedTarget.height > 0f) {
                paddedTarget.center.y > rootHeightPx * 0.48f
            } else {
                tutorialStep >= 2
            }

            Box(modifier = Modifier.fillMaxSize()) {
                // Dimmed scrim with crystal-clear rounded cutout right around the exact target element
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                ) {
                    drawRect(color = Color.Black.copy(alpha = 0.74f))

                    if (animatedRect.width > 4f && animatedRect.height > 4f) {
                        val topLeft = Offset(animatedRect.left, animatedRect.top)
                        val rectSize = Size(animatedRect.width, animatedRect.height)
                        val radius = CornerRadius(cornerPx, cornerPx)

                        drawRoundRect(
                            color = Color.Transparent,
                            topLeft = topLeft,
                            size = rectSize,
                            cornerRadius = radius,
                            blendMode = BlendMode.Clear
                        )
                        drawRoundRect(
                            color = BrandOrangeBright,
                            topLeft = topLeft,
                            size = rectSize,
                            cornerRadius = radius,
                            style = Stroke(width = strokePx)
                        )
                    }
                }

                // Tooltip card anchored opposite to target element (top OR bottom)
                val step = coachSteps[tutorialStep.coerceIn(0, coachSteps.lastIndex)]
                val isLast = tutorialStep == coachSteps.lastIndex

                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color(0xFF1F1A17).copy(alpha = 0.98f),
                    border = BorderStroke(1.5.dp, BrandOrangeBright.copy(alpha = 0.60f)),
                    shadowElevation = 18.dp,
                    modifier = Modifier
                        .align(if (targetIsInBottomHalf) Alignment.TopCenter else Alignment.BottomCenter)
                        .fillMaxWidth()
                        .then(
                            if (targetIsInBottomHalf) Modifier.statusBarsPadding()
                            else Modifier.navigationBarsPadding()
                        )
                        .padding(horizontal = 16.dp, vertical = 18.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${stringResource(R.string.guide_header)} • ${tutorialStep + 1}/${coachSteps.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = BrandOrangeBright,
                                fontWeight = FontWeight.Bold
                            )
                            TextButton(
                                onClick = onDismissTutorial,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.btn_skip),
                                    color = Color.White.copy(alpha = 0.72f)
                                )
                            }
                        }

                        Text(
                            text = stringResource(step.titleRes),
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )

                        Text(
                            text = stringResource(step.descRes),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.84f)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (tutorialStep > 0) {
                                OutlinedButton(
                                    onClick = { tutorialStep-- },
                                    shape = ButtonShape,
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.30f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp)
                                ) {
                                    Text(stringResource(R.string.btn_back), maxLines = 1)
                                }
                            }

                            Button(
                                onClick = {
                                    if (isLast) onDismissTutorial() else tutorialStep++
                                },
                                shape = ButtonShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = BrandOrange,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                            ) {
                                Text(
                                    text = stringResource(
                                        if (isLast) R.string.btn_start_using else R.string.btn_next
                                    ),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // GitHub Release Auto-Updater Dialog (Option 2: In-App Download & Install)
        availableRelease?.let { release ->
            AlertDialog(
                onDismissRequest = { if (!isDownloadingUpdate) availableRelease = null },
                containerColor = Color(0xFF1E1A18),
                titleContentColor = Color.White,
                textContentColor = Color.White.copy(alpha = 0.88f),
                title = {
                    Text(
                        text = stringResource(R.string.update_available_title, release.tagName),
                        style = MaterialTheme.typography.titleMedium
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.update_current_version, BuildConfig.VERSION_NAME),
                            style = MaterialTheme.typography.labelSmall,
                            color = BrandPeach
                        )
                        Text(
                            text = release.changelog.ifBlank { stringResource(R.string.update_no_notes) },
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 8,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isDownloadingUpdate) {
                            Spacer(Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { (downloadPercent / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = BrandOrangeBright,
                                trackColor = Color.White.copy(alpha = 0.16f)
                            )
                            Text(
                                text = stringResource(R.string.update_downloading, downloadPercent),
                                style = MaterialTheme.typography.labelSmall,
                                color = BrandPeach
                            )
                        }
                    }
                },
                confirmButton = {
                    if (release.apkDownloadUrl != null) {
                        Button(
                            enabled = !isDownloadingUpdate,
                            onClick = {
                                if (!GitHubUpdater.canInstallPackages(context)) {
                                    GitHubUpdater.openInstallPermissionSettings(context)
                                    updateStatusMessage = context.getString(R.string.update_allow_install)
                                    return@Button
                                }
                                scope.launch {
                                    isDownloadingUpdate = true
                                    downloadPercent = 0
                                    val dl = GitHubUpdater.downloadAndInstallApk(
                                        context = context,
                                        release = release,
                                        onProgress = { pct -> downloadPercent = pct }
                                    )
                                    isDownloadingUpdate = false
                                    dl.onSuccess {
                                        availableRelease = null
                                    }.onFailure { err ->
                                        updateStatusMessage = context.getString(
                                            R.string.update_error,
                                            err.localizedMessage ?: "Download error"
                                        )
                                        availableRelease = null
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BrandOrange,
                                contentColor = Color.White
                            )
                        ) {
                            Text(stringResource(R.string.update_download_install))
                        }
                    }
                },
                dismissButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(
                            enabled = !isDownloadingUpdate,
                            onClick = { GitHubUpdater.openRepoInBrowser(context, release.htmlUrl) }
                        ) {
                            Text(stringResource(R.string.update_open_release), color = BrandPeach)
                        }
                        TextButton(
                            enabled = !isDownloadingUpdate,
                            onClick = { availableRelease = null }
                        ) {
                            Text(stringResource(R.string.update_close), color = Color.White.copy(alpha = 0.72f))
                        }
                    }
                }
            )
        }

        // Update Status Dialog (Up-to-date / Error / Permission note)
        updateStatusMessage?.let { statusMsg ->
            AlertDialog(
                onDismissRequest = { updateStatusMessage = null },
                containerColor = Color(0xFF1E1A18),
                titleContentColor = Color.White,
                textContentColor = Color.White.copy(alpha = 0.88f),
                title = { Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleMedium) },
                text = { Text(statusMsg, style = MaterialTheme.typography.bodySmall) },
                confirmButton = {
                    TextButton(onClick = { updateStatusMessage = null }) {
                        Text(stringResource(R.string.update_close), color = BrandOrangeBright)
                    }
                }
            )
        }
    }
}

@Composable
private fun SectionHeader(
    icon: ImageVector,
    title: String,
    tint: Color = BrandOrangeBright
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = Color.White
        )
    }
}

@Composable
private fun DarkStatColumn(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.65f),
            maxLines = 1
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = if (highlight) BrandOrangeBright else Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

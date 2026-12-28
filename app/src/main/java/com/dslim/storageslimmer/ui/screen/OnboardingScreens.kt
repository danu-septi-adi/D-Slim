package com.dslim.storageslimmer.ui.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dslim.storageslimmer.R
import kotlinx.coroutines.launch
import kotlin.math.abs

private data class DisclaimerPageData(
    val emblemRes: Int,
    val bgRes: Int,
    val badgeRes: Int,
    val titleRes: Int,
    val descRes: Int,
    val hiRes: Int
)

private data class TutorialPageData(
    val icon: ImageVector,
    val badgeRes: Int,
    val titleRes: Int,
    val descRes: Int,
    val hiRes: Int
)

private val disclaimerPages = listOf(
    DisclaimerPageData(
        emblemRes = R.drawable.ic_disclaimer_vault,
        bgRes = R.drawable.bg_disclaimer_1,
        badgeRes = R.string.disc_1_badge,
        titleRes = R.string.disc_1_title,
        descRes = R.string.disc_1_desc,
        hiRes = R.string.disc_1_hi
    ),
    DisclaimerPageData(
        emblemRes = R.drawable.ic_disclaimer_shield,
        bgRes = R.drawable.bg_disclaimer_2,
        badgeRes = R.string.disc_2_badge,
        titleRes = R.string.disc_2_title,
        descRes = R.string.disc_2_desc,
        hiRes = R.string.disc_2_hi
    ),
    DisclaimerPageData(
        emblemRes = R.drawable.ic_disclaimer_pdf_seal,
        bgRes = R.drawable.bg_disclaimer_3,
        badgeRes = R.string.disc_3_badge,
        titleRes = R.string.disc_3_title,
        descRes = R.string.disc_3_desc,
        hiRes = R.string.disc_3_hi
    )
)

private val tutorialPages = listOf(
    TutorialPageData(Icons.Default.FolderOpen, R.string.tut_1_badge, R.string.tut_1_title, R.string.tut_1_desc, R.string.tut_1_hi),
    TutorialPageData(Icons.Default.Speed, R.string.tut_2_badge, R.string.tut_2_title, R.string.tut_2_desc, R.string.tut_2_hi),
    TutorialPageData(Icons.Default.Compare, R.string.tut_3_badge, R.string.tut_3_title, R.string.tut_3_desc, R.string.tut_3_hi),
    TutorialPageData(Icons.Default.RateReview, R.string.tut_4_badge, R.string.tut_4_title, R.string.tut_4_desc, R.string.tut_4_hi)
)

/**
 * Fully synchronized, finger-locked Disclaimer Onboarding:
 * - Every layer (background crossfade + parallax, 3D glass emblem scale/tilt, and frosted text card)
 *   is driven by the exact same continuous `scrollPosition` with zero discrete snaps or desync.
 */
@Composable
fun DisclaimerSlidesScreen(
    onAccepted: () -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { disclaimerPages.size })
    val scope = rememberCoroutineScope()
    var agreed by remember { mutableStateOf(false) }
    val isLastPage = pagerState.currentPage == disclaimerPages.lastIndex

    // Exact continuous scroll position (e.g. 0.0 -> 0.5 -> 1.0 -> 2.0)
    val scrollPosition = pagerState.currentPage + pagerState.currentPageOffsetFraction

    // Subtle continuous ambient motion
    val infinite = rememberInfiniteTransition(label = "ambient_motion")
    val kenBurnsScale by infinite.animateFloat(
        initialValue = 1.04f,
        targetValue = 1.10f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 11000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ken_burns"
    )
    val floatY by infinite.animateFloat(
        initialValue = -8f,
        targetValue = 8f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "float_y"
    )
    val auraAlpha by infinite.animateFloat(
        initialValue = 0.24f,
        targetValue = 0.46f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aura_alpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0D0C0B))
    ) {
        // 1. Continuous crossfading + parallax full-bleed studio backgrounds (zero discrete snap)
        disclaimerPages.forEachIndexed { index, page ->
            val distance = abs(scrollPosition - index)
            val bgAlpha = (1f - distance).coerceIn(0f, 1f)
            if (bgAlpha > 0.005f) {
                Image(
                    painter = painterResource(id = page.bgRes),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = bgAlpha
                            scaleX = kenBurnsScale
                            scaleY = kenBurnsScale
                            translationX = (index - scrollPosition) * 90f
                        }
                )
            }
        }

        // Smooth vertical editorial scrim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Black.copy(alpha = 0.40f),
                            0.38f to Color.Transparent,
                            0.60f to Color(0xFF100E0D).copy(alpha = 0.68f),
                            1.0f to Color(0xFF0C0B0A).copy(alpha = 0.96f)
                        )
                    )
                )
        )

        // 2. Single synchronized HorizontalPager driving BOTH the 3D emblem AND the frosted card
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            beyondViewportPageCount = 1
        ) { pageIndex ->
            val page = disclaimerPages[pageIndex]
            val offset = (pageIndex - scrollPosition) // 0 when centered, -1 left, +1 right
            val absOffset = abs(offset).coerceIn(0f, 1f)
            val easedFade = (1f - absOffset * 1.15f).coerceIn(0f, 1f)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(64.dp))

                // Upper focal area: realistic 3D glass emblem with breathing warm aura
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(210.dp)
                            .graphicsLayer {
                                alpha = auraAlpha * easedFade
                                translationY = floatY
                                scaleX = 1f - absOffset * 0.25f
                                scaleY = 1f - absOffset * 0.25f
                            }
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        Color(0xFFFF8826).copy(alpha = 0.72f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )

                    Image(
                        painter = painterResource(id = page.emblemRes),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(182.dp)
                            .graphicsLayer {
                                alpha = easedFade
                                translationX = offset * 120f
                                translationY = floatY * 0.75f + absOffset * 28f
                                val s = 1f - absOffset * 0.22f
                                scaleX = s
                                scaleY = s
                                rotationZ = offset * 7f
                            }
                    )
                }

                // Frosted dark glass text card — glides smoothly locked to finger swipe
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color(0xFF1A1715).copy(alpha = 0.82f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            alpha = (1f - absOffset * 0.9f).coerceIn(0f, 1f)
                            translationY = absOffset * 32f
                            val s = 1f - absOffset * 0.04f
                            scaleX = s
                            scaleY = s
                        }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.Start,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(page.badgeRes),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFF9A42),
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(page.titleRes),
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White
                        )
                        Text(
                            text = stringResource(page.descRes),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.84f)
                        )
                        Spacer(Modifier.height(2.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFE85D04).copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, Color(0xFFFF9A42).copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(page.hiRes),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFFFE5D0),
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                // Reserved space for bottom controls (keeps pager layout height rock-solid)
                Spacer(Modifier.height(166.dp))
            }
        }

        // 3. Floating Top Editorial Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(id = R.drawable.logo_storage_slimmer),
                    contentDescription = null,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(9.dp))
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }

            Surface(
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
            ) {
                Text(
                    text = "${pagerState.currentPage + 1} / ${disclaimerPages.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }

        // 4. Bottom Fixed Controls (Checkbox + Smooth Pill Dots + Symmetrical 52dp Buttons)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                this@Column.AnimatedVisibility(
                    visible = isLastPage,
                    enter = fadeIn(tween(260)),
                    exit = fadeOut(tween(180))
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = agreed,
                            onCheckedChange = { agreed = it },
                            colors = CheckboxDefaults.colors(
                                checkedColor = Color(0xFFE85D04),
                                uncheckedColor = Color.White.copy(alpha = 0.6f),
                                checkmarkColor = Color.White
                            )
                        )
                        Text(
                            text = stringResource(R.string.disclaimer_checkbox),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                }
            }

            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                AnimatedPagerDots(
                    count = disclaimerPages.size,
                    current = pagerState.currentPage,
                    activeColor = Color(0xFFFF8826),
                    inactiveColor = Color.White.copy(alpha = 0.28f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (pagerState.currentPage > 0) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                pagerState.animateScrollToPage(
                                    page = pagerState.currentPage - 1,
                                    animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing)
                                )
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.38f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                    ) {
                        Text(stringResource(R.string.btn_back), maxLines = 1)
                    }
                }

                Button(
                    onClick = {
                        if (isLastPage) onAccepted()
                        else scope.launch {
                            pagerState.animateScrollToPage(
                                page = pagerState.currentPage + 1,
                                animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing)
                            )
                        }
                    },
                    enabled = !isLastPage || agreed,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFE85D04),
                        contentColor = Color.White,
                        disabledContainerColor = Color.White.copy(alpha = 0.16f),
                        disabledContentColor = Color.White.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                ) {
                    Text(
                        text = stringResource(
                            if (isLastPage) R.string.btn_agree_continue
                            else R.string.btn_next
                        ),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun TutorialSlidesScreen(
    onFinishOrSkip: () -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { tutorialPages.size })
    val scope = rememberCoroutineScope()
    val isLastPage = pagerState.currentPage == tutorialPages.lastIndex

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.guide_header),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                TextButton(onClick = onFinishOrSkip) {
                    Text(stringResource(R.string.btn_skip))
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) { pageIndex ->
                SlideContentCard(page = tutorialPages[pageIndex])
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                AnimatedPagerDots(
                    count = tutorialPages.size,
                    current = pagerState.currentPage,
                    activeColor = MaterialTheme.colorScheme.primary,
                    inactiveColor = MaterialTheme.colorScheme.outlineVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (pagerState.currentPage > 0) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    pagerState.animateScrollToPage(
                                        page = pagerState.currentPage - 1,
                                        animationSpec = tween(420, easing = FastOutSlowInEasing)
                                    )
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                        ) {
                            Text(stringResource(R.string.btn_back), maxLines = 1)
                        }
                    }

                    Button(
                        onClick = {
                            if (isLastPage) onFinishOrSkip()
                            else scope.launch {
                                pagerState.animateScrollToPage(
                                    page = pagerState.currentPage + 1,
                                    animationSpec = tween(420, easing = FastOutSlowInEasing)
                                )
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                    ) {
                        Text(
                            text = stringResource(
                                if (isLastPage) R.string.btn_start_using
                                else R.string.btn_next
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SlideContentCard(page: TutorialPageData) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(92.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = page.icon,
                contentDescription = null,
                modifier = Modifier.size(44.dp),
                tint = MaterialTheme.colorScheme.secondary
            )
        }

        Spacer(Modifier.height(22.dp))

        Text(
            text = stringResource(page.badgeRes),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = stringResource(page.titleRes),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(12.dp))

        Text(
            text = stringResource(page.descRes),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(22.dp))

        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = stringResource(page.hiRes),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun AnimatedPagerDots(
    count: Int,
    current: Int,
    activeColor: Color,
    inactiveColor: Color
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(count) { index ->
            val width by animateDpAsState(
                targetValue = if (index == current) 26.dp else 8.dp,
                animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
                label = "dot_width"
            )
            Box(
                modifier = Modifier
                    .size(width = width, height = 8.dp)
                    .clip(CircleShape)
                    .background(if (index == current) activeColor else inactiveColor)
            )
        }
    }
}

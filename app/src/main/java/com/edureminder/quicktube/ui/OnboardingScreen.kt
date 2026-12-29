package com.edureminder.quicktube.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import com.edureminder.quicktube.R
import com.edureminder.quicktube.core.designsystem.GlassCard
import com.edureminder.quicktube.core.designsystem.IconTile
import com.edureminder.quicktube.core.designsystem.LocalQtExtras
import com.edureminder.quicktube.core.designsystem.PillButton
import com.edureminder.quicktube.core.designsystem.QtGlassBackdrop
import com.edureminder.quicktube.core.designsystem.QtGlassIntensity
import com.edureminder.quicktube.core.designsystem.icon.BrandIcons
import com.edureminder.quicktube.core.designsystem.icon.QtIcons
import com.edureminder.quicktube.core.designsystem.pressable
import com.edureminder.quicktube.core.designsystem.qtIsReducedMotion
import kotlinx.coroutines.launch

private data class OnboardingHighlight(
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val tint: Color,
)

private data class OnboardingPage(
    val title: String,
    val description: String,
    val heroIcon: ImageVector? = null,
    val heroTint: Color = Color.Unspecified,
    val useLottie: Boolean = false,
    val highlights: List<OnboardingHighlight> = emptyList(),
)

/**
 * Short, skippable onboarding tutorial shown on first launch (and replayable from Home or Settings).
 * Built strictly from DUO Tube's existing design system and honors reduced motion and theme settings.
 */
@Composable
fun OnboardingScreen(onFinish: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val ex = LocalQtExtras.current
    val haptic = LocalHapticFeedback.current
    val reducedMotion = qtIsReducedMotion()
    val scope = rememberCoroutineScope()

    val pages = listOf(
        OnboardingPage(
            title = "Welcome to DUO Tube",
            description = "Watch, listen, save media, and chat privately — designed for smooth Android use.",
            useLottie = true,
            highlights = listOf(
                OnboardingHighlight(
                    icon = QtIcons.Shield,
                    title = "Privacy by default",
                    subtitle = "No forced logins; your files and history stay on your device.",
                    tint = Color(0xFF2FCB7A),
                ),
            ),
        ),
        OnboardingPage(
            title = "Save media in one tap",
            description = "Copy a link from YouTube or Instagram, or use Android's Share sheet to send it straight here.",
            heroIcon = QtIcons.Download,
            heroTint = Color(0xFF4C8DFF),
            highlights = listOf(
                OnboardingHighlight(
                    icon = QtIcons.ContentPaste,
                    title = "Quick Paste on Home",
                    subtitle = "Tap Paste in the search bar to detect links right away.",
                    tint = ex.brandStart,
                ),
                OnboardingHighlight(
                    icon = QtIcons.Checklist,
                    title = "Bulk & quality choices",
                    subtitle = "Pick video resolution or audio-only, or queue multiple links.",
                    tint = Color(0xFFFF8A3D),
                ),
            ),
        ),
        OnboardingPage(
            title = "Navigate faster",
            description = "Your five main tabs live in the bottom dock so everything is within thumb reach.",
            heroIcon = QtIcons.PlayCircle,
            heroTint = Color(0xFFFF2442),
            highlights = listOf(
                OnboardingHighlight(
                    icon = BrandIcons.YouTube,
                    title = "YouTube tab",
                    subtitle = "Browse feeds, Shorts, history, and playlists with an open search bar.",
                    tint = Color(0xFFFF2442),
                ),
                OnboardingHighlight(
                    icon = QtIcons.MusicNote,
                    title = "Music Vibes & Library",
                    subtitle = "Swipe songs, explore moods, and play downloads offline in Play.",
                    tint = Color(0xFF9B6BFF),
                ),
            ),
        ),
        OnboardingPage(
            title = "Chat, Status & Vault",
            description = "All extra privacy and media tools sit one tap away on Home and in Settings.",
            heroIcon = QtIcons.Lock,
            heroTint = Color(0xFF9B6BFF),
            highlights = listOf(
                OnboardingHighlight(
                    icon = BrandIcons.WhatsApp,
                    title = "Status Saver",
                    subtitle = "View and keep WhatsApp status photos and videos.",
                    tint = Color(0xFF2FCB7A),
                ),
                OnboardingHighlight(
                    icon = QtIcons.Lock,
                    title = "Private Chat & Vault",
                    subtitle = "Use encrypted Matrix rooms and lock sensitive media with a PIN or biometrics.",
                    tint = Color(0xFFFF5C93),
                ),
            ),
        ),
    )

    val pager = rememberPagerState { pages.size }
    val isLast = pager.currentPage == pages.lastIndex

    QtGlassBackdrop(tint = ex.brandStart) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top bar with step label and always-visible Skip button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "${pager.currentPage + 1} of ${pages.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = cs.onSurfaceVariant,
                )
                TextButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onFinish()
                    },
                ) {
                    Text(
                        "Skip",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isLast) cs.onSurfaceVariant else cs.primary,
                    )
                }
            }

            HorizontalPager(
                state = pager,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) { index ->
                val page = pages[index]
                OnboardingSlide(page = page, reducedMotion = reducedMotion)
            }

            // Bottom indicator + Back / Next (or Get started) controls
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(pages.size) { i ->
                        val active = i == pager.currentPage
                        val width by animateDpAsState(
                            targetValue = if (active) 26.dp else 8.dp,
                            animationSpec = spring(dampingRatio = 0.8f, stiffness = 420f),
                            label = "dotW",
                        )
                        val color by animateColorAsState(
                            targetValue = if (active) cs.primary else cs.outlineVariant,
                            label = "dotC",
                        )
                        Box(
                            Modifier
                                .height(8.dp)
                                .width(width)
                                .clip(CircleShape)
                                .background(color)
                                .pressable(scaleDown = 0.9f, onClick = {
                                    scope.launch {
                                        if (reducedMotion) pager.scrollToPage(i)
                                        else pager.animateScrollToPage(i)
                                    }
                                }),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (pager.currentPage > 0) {
                        PillButton(
                            text = "Back",
                            secondary = true,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                scope.launch {
                                    val target = pager.currentPage - 1
                                    if (reducedMotion) pager.scrollToPage(target)
                                    else pager.animateScrollToPage(target)
                                }
                            },
                        )
                    }
                    PillButton(
                        text = if (isLast) "Get started" else "Next",
                        icon = if (isLast) QtIcons.Check else null,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (isLast) {
                                onFinish()
                            } else {
                                scope.launch {
                                    val target = pager.currentPage + 1
                                    if (reducedMotion) pager.scrollToPage(target)
                                    else pager.animateScrollToPage(target)
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardingSlide(page: OnboardingPage, reducedMotion: Boolean) {
    val cs = MaterialTheme.colorScheme
    val ex = LocalQtExtras.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (page.useLottie) {
            val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.resso))
            val progress by animateLottieCompositionAsState(
                composition = composition,
                iterations = if (reducedMotion) 1 else LottieConstants.IterateForever,
                isPlaying = !reducedMotion,
            )
            Box(
                Modifier
                    .size(168.dp)
                    .clip(RoundedCornerShape(36.dp))
                    .background(cs.surfaceContainerLow.copy(alpha = if (ex.isDark) 0.55f else 0.8f))
                    .border(1.dp, Color.White.copy(alpha = if (ex.isDark) 0.16f else 0.5f), RoundedCornerShape(36.dp)),
                contentAlignment = Alignment.Center,
            ) {
                LottieAnimation(
                    composition = composition,
                    progress = { progress },
                    modifier = Modifier.size(136.dp),
                )
            }
        } else if (page.heroIcon != null) {
            val tint = if (page.heroTint == Color.Unspecified) ex.brandStart else page.heroTint
            Box(
                Modifier
                    .size(116.dp)
                    .clip(RoundedCornerShape(32.dp))
                    .background(tint.copy(alpha = if (ex.isDark) 0.22f else 0.14f))
                    .border(1.dp, tint.copy(alpha = 0.30f), RoundedCornerShape(32.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(page.heroIcon, null, tint = tint, modifier = Modifier.size(54.dp))
            }
        }

        Spacer(Modifier.height(28.dp))

        Text(
            page.title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center,
            color = cs.onBackground,
            modifier = Modifier.widthIn(max = 420.dp),
        )

        Spacer(Modifier.height(10.dp))

        Text(
            page.description,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = cs.onSurfaceVariant,
            modifier = Modifier.widthIn(max = 420.dp),
        )

        if (page.highlights.isNotEmpty()) {
            Spacer(Modifier.height(24.dp))
            Column(
                modifier = Modifier.fillMaxWidth().widthIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                page.highlights.forEach { item ->
                    GlassCard(Modifier.fillMaxWidth(), intensity = QtGlassIntensity.REGULAR) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            IconTile(item.icon, tint = item.tint, size = 40.dp)
                            Column(Modifier.weight(1f)) {
                                Text(
                                    item.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = cs.onSurface,
                                )
                                Text(
                                    item.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

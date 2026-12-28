package com.edureminder.quicktube.core.designsystem

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.edureminder.quicktube.core.designsystem.icon.QtIcons
import com.edureminder.quicktube.core.model.AnimationIntensity

object QtMotion {
    val press = spring<Float>(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
    val gentle = spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
    val snappy = spring<Float>(dampingRatio = 0.68f, stiffness = 520f)
    val sheet = spring<Float>(dampingRatio = 0.84f, stiffness = 360f)
}

@Composable
fun qtMotionScale(): Float = when (LocalQtExtras.current.animationIntensity) {
    AnimationIntensity.NORMAL -> 1f
    AnimationIntensity.SUBTLE -> 0.5f
    AnimationIntensity.REDUCED -> 0f
}

@Composable
fun qtIsReducedMotion(): Boolean = LocalQtExtras.current.animationIntensity == AnimationIntensity.REDUCED

/**
 * Clickable with a subtle "squish" on press, accent ripple and optional haptic tick —
 * honors [AnimationIntensity] from Appearance Studio & OS Reduced Motion.
 */
fun Modifier.pressable(
    enabled: Boolean = true,
    scaleDown: Float = 0.96f,
    haptic: Boolean = false,
    bounded: Boolean = true,
    role: Role? = Role.Button,
    onClick: () -> Unit,
): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val motionScale = qtMotionScale()
    val targetScale = if (pressed && enabled && motionScale > 0f) {
        1f - (1f - scaleDown) * motionScale
    } else {
        1f
    }
    val scale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = if (motionScale == 0f) tween(0) else QtMotion.press,
        label = "press",
    )
    val hf = LocalHapticFeedback.current
    this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(
            interactionSource = interaction,
            indication = ripple(bounded = bounded),
            enabled = enabled,
            role = role,
        ) {
            if (haptic) hf.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        }
}

/** Staggered entrance animation (fade + slight vertical slide) for feed rows & dashboard tiles. */
fun Modifier.staggeredEntrance(index: Int): Modifier = composed {
    val scale = qtMotionScale()
    if (scale == 0f) return@composed this
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        val delayMs = (index.coerceAtMost(8) * 28 * scale).toInt()
        if (delayMs > 0) kotlinx.coroutines.delay(delayMs.toLong())
        progress.animateTo(1f, tween(durationMillis = (220 * scale).toInt().coerceAtLeast(80), easing = FastOutSlowInEasing))
    }
    graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * 18f * scale
    }
}

/** Animated loading placeholder ("skeleton") instead of spinners for content that has a known shape. */
fun Modifier.shimmer(): Modifier = composed {
    val base = MaterialTheme.colorScheme.surfaceContainerHigh
    if (qtIsReducedMotion()) return@composed background(base)
    val highlight = MaterialTheme.colorScheme.surfaceContainerHighest
    val t = rememberInfiniteTransition(label = "shimmer")
    val x = t.animateFloat(-600f, 1600f, infiniteRepeatable(tween(1300, easing = LinearEasing)), label = "x")
    drawBehind {
        val p = x.value
        drawRect(Brush.linearGradient(listOf(base, highlight, base), start = Offset(p, 0f), end = Offset(p + 500f, 260f)))
    }
}

/** Like / Heart icon with spring pop + subtle ring halo burst + smooth tint transition. */
@Composable
fun QtAnimatedLikeIcon(
    liked: Boolean,
    modifier: Modifier = Modifier,
    likedIcon: ImageVector = QtIcons.Favorite,
    unlikedIcon: ImageVector = QtIcons.FavoriteBorder,
    activeTint: Color = Color(0xFFFF3B5C),
    inactiveTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    iconSize: Dp = 22.dp,
) {
    val motionScale = qtMotionScale()
    val tint by animateColorAsState(if (liked) activeTint else inactiveTint, tween(180), label = "likeTint")
    val pop = remember { Animatable(1f) }
    val ring = remember { Animatable(0f) }

    LaunchedEffect(liked) {
        if (liked && motionScale > 0f) {
            pop.snapTo(1f)
            pop.animateTo(1f + 0.28f * motionScale, tween(110, easing = FastOutSlowInEasing))
            pop.animateTo(1f, QtMotion.snappy)
            ring.snapTo(0.15f)
            ring.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
            ring.snapTo(0f)
        }
    }

    Box(modifier.size(iconSize + 10.dp), contentAlignment = Alignment.Center) {
        if (ring.value > 0f && motionScale > 0f) {
            Canvas(Modifier.matchParentSize()) {
                val r = (size.minDimension / 2f) * (0.55f + ring.value * 0.55f)
                drawCircle(
                    color = activeTint.copy(alpha = (1f - ring.value) * 0.55f),
                    radius = r,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }
        Icon(
            imageVector = if (liked) likedIcon else unlikedIcon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier
                .size(iconSize)
                .graphicsLayer { scaleX = pop.value; scaleY = pop.value },
        )
    }
}

/** Notification bell icon that wiggles gently on tap or unread badge updates. */
@Composable
fun QtAnimatedBellIcon(
    triggerKey: Any?,
    modifier: Modifier = Modifier,
    icon: ImageVector = QtIcons.Notifications,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    iconSize: Dp = 22.dp,
) {
    val motionScale = qtMotionScale()
    val rot = remember { Animatable(0f) }
    LaunchedEffect(triggerKey) {
        if (triggerKey != null && triggerKey != 0 && triggerKey != false && motionScale > 0f) {
            val deg = 14f * motionScale
            rot.animateTo(deg, tween(70))
            rot.animateTo(-deg, tween(90))
            rot.animateTo(deg * 0.5f, tween(80))
            rot.animateTo(0f, tween(100))
        }
    }
    Icon(
        imageVector = icon,
        contentDescription = null,
        tint = tint,
        modifier = modifier
            .size(iconSize)
            .graphicsLayer { rotationZ = rot.value },
    )
}

/** Play / Pause morphing icon across players and floating controls. */
@Composable
fun QtAnimatedPlayPauseIcon(
    playing: Boolean,
    modifier: Modifier = Modifier,
    playIcon: ImageVector = QtIcons.Play,
    pauseIcon: ImageVector = QtIcons.Pause,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    iconSize: Dp = 24.dp,
) {
    val reduced = qtIsReducedMotion()
    AnimatedContent(
        targetState = playing,
        transitionSpec = {
            if (reduced) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
            else (fadeIn(tween(150)) + scaleIn(initialScale = 0.78f, animationSpec = QtMotion.snappy)) togetherWith
                (fadeOut(tween(110)) + scaleOut(targetScale = 0.78f))
        },
        modifier = modifier,
        label = "playPause",
    ) { isPlaying ->
        Icon(
            imageVector = if (isPlaying) pauseIcon else playIcon,
            contentDescription = if (isPlaying) "Pause" else "Play",
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}

/** Animated download arrow -> circular progress ring -> crisp checkmark completion pop. */
@Composable
fun QtAnimatedDownloadIcon(
    downloading: Boolean,
    completed: Boolean,
    progress: Float = 0f,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
    iconSize: Dp = 20.dp,
) {
    val motionScale = qtMotionScale()
    val pop = remember { Animatable(1f) }
    LaunchedEffect(completed) {
        if (completed && motionScale > 0f) {
            pop.snapTo(0.8f)
            pop.animateTo(1f + 0.16f * motionScale, tween(140))
            pop.animateTo(1f, QtMotion.snappy)
        }
    }
    Box(modifier.size(iconSize + 8.dp), contentAlignment = Alignment.Center) {
        when {
            downloading -> {
                CircularProgressIndicator(
                    progress = { progress.coerceIn(0.05f, 1f) },
                    modifier = Modifier.size(iconSize + 4.dp),
                    color = tint,
                    strokeWidth = 2.dp,
                )
                Icon(
                    QtIcons.Download,
                    contentDescription = "Downloading",
                    tint = tint,
                    modifier = Modifier.size(iconSize * 0.68f),
                )
            }
            completed -> {
                Icon(
                    QtIcons.DownloadDone,
                    contentDescription = "Downloaded",
                    tint = QtColors.Success,
                    modifier = Modifier
                        .size(iconSize)
                        .graphicsLayer { scaleX = pop.value; scaleY = pop.value },
                )
            }
            else -> {
                Icon(
                    QtIcons.Download,
                    contentDescription = "Download",
                    tint = tint,
                    modifier = Modifier.size(iconSize),
                )
            }
        }
    }
}

/** Smooth Subscribe pill morphing cleanly between Subscribe and Subscribed + Bell badge. */
@Composable
fun QtAnimatedSubscribePill(
    subscribed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subscriberLabel: String? = null,
) {
    val cs = MaterialTheme.colorScheme
    val ex = LocalQtExtras.current
    val motionScale = qtMotionScale()
    val shape = RoundedCornerShape(50)
    val bg by animateColorAsState(
        targetValue = if (subscribed) cs.surfaceContainerHighest else ex.brandStart,
        animationSpec = tween(if (motionScale == 0f) 0 else 220),
        label = "subBg",
    )
    val fg by animateColorAsState(
        targetValue = if (subscribed) cs.onSurface else cs.onPrimary,
        animationSpec = tween(if (motionScale == 0f) 0 else 220),
        label = "subFg",
    )
    val padEnd by animateDpAsState(if (subscribed) 12.dp else 16.dp, label = "subPad")
    Row(
        modifier
            .height(36.dp)
            .clip(shape)
            .background(bg, shape)
            .border(0.9.dp, Color.White.copy(alpha = if (subscribed) 0.16f else 0.34f), shape)
            .pressable(scaleDown = 0.94f, haptic = true, onClick = onClick)
            .padding(start = 14.dp, end = padEnd),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (subscribed) {
            QtAnimatedBellIcon(
                triggerKey = subscribed,
                tint = fg,
                iconSize = 16.dp,
            )
        }
        Text(
            text = when {
                subscribed -> "Subscribed"
                !subscriberLabel.isNullOrBlank() -> "Subscribe · $subscriberLabel"
                else -> "Subscribe"
            },
            color = fg,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

/** Lightweight animated equalizer bars for currently playing music tracks. */
@Composable
fun QtEqualizerBars(
    playing: Boolean,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    barCount: Int = 3,
    height: Dp = 14.dp,
) {
    val reduced = qtIsReducedMotion()
    val transition = rememberInfiniteTransition(label = "eq")
    val phases = List(barCount) { idx ->
        if (playing && !reduced) {
            transition.animateFloat(
                initialValue = 0.25f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 360 + idx * 120, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "bar$idx",
            )
        } else {
            remember(playing) { androidx.compose.runtime.mutableFloatStateOf(if (playing) 0.7f else 0.28f) }
        }
    }
    Row(
        modifier = modifier.height(height),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        phases.forEach { frac ->
            Box(
                Modifier
                    .width(3.dp)
                    .height(height * frac.value.coerceIn(0.22f, 1f))
                    .clip(RoundedCornerShape(50))
                    .background(color),
            )
        }
    }
}

package com.edureminder.quicktube.core.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.edureminder.quicktube.core.designsystem.LocalQtExtras
import com.edureminder.quicktube.core.designsystem.PillButton
import com.edureminder.quicktube.core.designsystem.QtGlassIntensity
import com.edureminder.quicktube.core.designsystem.icon.QtIcons
import com.edureminder.quicktube.core.designsystem.liquidGlass
import com.edureminder.quicktube.core.designsystem.pressable
import com.edureminder.quicktube.core.model.VaultAuthMode
import kotlinx.coroutines.delay
import kotlin.math.hypot

fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

fun canAuthenticateBiometric(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
    val bm = context.getSystemService(BiometricManager::class.java) ?: return false
    val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK)
    } else {
        @Suppress("DEPRECATION")
        bm.canAuthenticate()
    }
    return result == BiometricManager.BIOMETRIC_SUCCESS
}

fun promptDeviceBiometric(
    activity: Activity,
    title: String = "Unlock DUO Vault",
    subtitle: String = "Verify your identity to continue",
    negativeLabel: String = "Use lock code",
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
    val executor = ContextCompat.getMainExecutor(activity)
    BiometricPrompt.Builder(activity)
        .setTitle(title)
        .setSubtitle(subtitle)
        .setNegativeButton(negativeLabel, executor) { _, _ -> }
        .build()
        .authenticate(
            CancellationSignal(),
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) = onSuccess()
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                    if (errorCode != BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED &&
                        errorCode != BiometricPrompt.BIOMETRIC_ERROR_CANCELED
                    ) {
                        onError(errString?.toString() ?: "Biometric verification unavailable")
                    }
                }
            },
        )
}

/**
 * Multi-mode Liquid Glass authentication pad supporting 4-digit PIN, 3x3 Pattern,
 * flexible Numeric Code, and Alphanumeric Password with optional biometric-first auto-prompt.
 */
@Composable
fun VaultAuthPad(
    title: String,
    mode: VaultAuthMode = VaultAuthMode.PIN,
    confirmStep: Boolean = false,
    allowModeSwitch: Boolean = false,
    onModeChange: ((VaultAuthMode) -> Unit)? = null,
    lockoutUntilMs: Long = 0L,
    autoBiometricPrompt: Boolean = false,
    onBiometricClick: (() -> Unit)? = null,
    onForgotClick: (() -> Unit)? = null,
    onComplete: (String) -> Boolean,
) {
    val ex = LocalQtExtras.current
    val haptic = LocalHapticFeedback.current
    var activeMode by remember(mode, allowModeSwitch) { mutableStateOf(mode) }
    var entered by remember(activeMode) { mutableStateOf("") }
    var first by remember(activeMode) { mutableStateOf<String?>(null) }
    var error by remember(activeMode) { mutableStateOf<String?>(null) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var biometricTriggered by remember { mutableStateOf(false) }

    val remainingSec = ((lockoutUntilMs - nowMs).coerceAtLeast(0L) + 999L) / 1000L
    val isLockedOut = !confirmStep && remainingSec > 0L

    LaunchedEffect(lockoutUntilMs) {
        while (System.currentTimeMillis() < lockoutUntilMs) {
            nowMs = System.currentTimeMillis()
            delay(500L)
        }
        nowMs = System.currentTimeMillis()
    }

    LaunchedEffect(autoBiometricPrompt, onBiometricClick, lockoutUntilMs, confirmStep) {
        if (autoBiometricPrompt && !confirmStep && !biometricTriggered &&
            onBiometricClick != null && System.currentTimeMillis() >= lockoutUntilMs
        ) {
            biometricTriggered = true
            onBiometricClick()
        }
    }

    fun submitSecret(secret: String) {
        if (isLockedOut) return
        val minLen = 4
        if (confirmStep && first == null) {
            if (activeMode == VaultAuthMode.PASSWORD && secret.length < minLen) {
                error = "Use at least 4 characters"
                return
            }
            if (activeMode == VaultAuthMode.NUMERIC && secret.length < minLen) {
                error = "Enter at least 4 digits"
                return
            }
            first = secret
            entered = ""
            error = null
        } else if (confirmStep && first != secret) {
            error = "Entries do not match — try again"
            first = null
            entered = ""
        } else if (!onComplete(secret)) {
            error = when (activeMode) {
                VaultAuthMode.PIN -> "Wrong PIN"
                VaultAuthMode.PATTERN -> "Wrong pattern"
                VaultAuthMode.NUMERIC -> "Wrong numeric code"
                VaultAuthMode.PASSWORD -> "Wrong password"
            }
            entered = ""
        }
    }

    fun pressDigit(d: String) {
        if (isLockedOut) return
        val maxLen = if (activeMode == VaultAuthMode.PIN) 4 else 12
        if (entered.length >= maxLen) return
        entered += d
        error = null
        if (activeMode == VaultAuthMode.PIN && entered.length == 4) {
            submitSecret(entered)
        }
    }

    val headerText = if (confirmStep && first != null) {
        when (activeMode) {
            VaultAuthMode.PIN -> "Confirm your PIN"
            VaultAuthMode.PATTERN -> "Draw pattern again to confirm"
            VaultAuthMode.NUMERIC -> "Confirm your numeric code"
            VaultAuthMode.PASSWORD -> "Confirm your password"
        }
    } else {
        title
    }

    val statusText = when {
        isLockedOut -> "Too many attempts · Try again in ${remainingSec}s"
        error != null -> error!!
        else -> " "
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier.size(60.dp).liquidGlass(CircleShape, QtGlassIntensity.ELEVATED, tint = ex.brandStart),
            contentAlignment = Alignment.Center,
        ) {
            Icon(QtIcons.Lock, null, Modifier.size(28.dp), tint = MaterialTheme.colorScheme.primary)
        }

        Text(
            headerText,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 12.dp),
        )

        if (allowModeSwitch && first == null) {
            Row(
                Modifier
                    .padding(top = 10.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                VaultAuthMode.entries.forEach { m ->
                    val label = when (m) {
                        VaultAuthMode.PIN -> "4-PIN"
                        VaultAuthMode.PATTERN -> "Pattern"
                        VaultAuthMode.NUMERIC -> "Numeric"
                        VaultAuthMode.PASSWORD -> "Password"
                    }
                    FilterChip(
                        selected = activeMode == m,
                        onClick = {
                            activeMode = m
                            entered = ""
                            first = null
                            error = null
                            onModeChange?.invoke(m)
                        },
                        label = { Text(label) },
                    )
                }
            }
        }

        Text(
            statusText,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp),
        )

        when (activeMode) {
            VaultAuthMode.PIN, VaultAuthMode.NUMERIC -> {
                val dotCount = if (activeMode == VaultAuthMode.PIN) 4 else entered.length.coerceAtLeast(4).coerceAtMost(10)
                Row(Modifier.padding(vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    repeat(dotCount) { i ->
                        val filled = i < entered.length
                        Box(
                            Modifier
                                .size(15.dp)
                                .then(
                                    if (filled) {
                                        Modifier
                                            .shadow(10.dp, CircleShape, ambientColor = ex.brandStart, spotColor = ex.brandStart)
                                            .clip(CircleShape)
                                            .background(ex.brand)
                                    } else {
                                        Modifier
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f))
                                            .border(1.2.dp, Color.White.copy(alpha = if (ex.isDark) 0.32f else 0.7f), CircleShape)
                                    },
                                ),
                        )
                    }
                }
                val bottomLeftKey = if (activeMode == VaultAuthMode.NUMERIC) "<" else ""
                val bottomRightKey = if (activeMode == VaultAuthMode.NUMERIC) "OK" else "<"
                listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf(bottomLeftKey, "0", bottomRightKey),
                ).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                        row.forEach { k ->
                            when {
                                k.isEmpty() -> Spacer(Modifier.size(70.dp))
                                k == "OK" -> {
                                    val canSubmit = !isLockedOut && entered.length >= 4
                                    Box(
                                        Modifier
                                            .size(70.dp)
                                            .liquidGlass(CircleShape, QtGlassIntensity.ELEVATED, tint = if (canSubmit) ex.brandStart else null)
                                            .pressable(enabled = canSubmit, scaleDown = 0.90f, haptic = true) {
                                                submitSecret(entered)
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            QtIcons.Check,
                                            "Confirm",
                                            tint = if (canSubmit) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                        )
                                    }
                                }
                                else -> {
                                    Box(
                                        Modifier
                                            .size(70.dp)
                                            .liquidGlass(CircleShape, QtGlassIntensity.ELEVATED)
                                            .pressable(enabled = !isLockedOut, scaleDown = 0.90f, haptic = true) {
                                                if (k == "<") {
                                                    entered = entered.dropLast(1)
                                                    error = null
                                                } else {
                                                    pressDigit(k)
                                                }
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (k == "<") Icon(QtIcons.Backspace, "Delete", tint = MaterialTheme.colorScheme.onSurface)
                                        else Text(k, fontSize = 25.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            VaultAuthMode.PATTERN -> {
                Spacer(Modifier.height(10.dp))
                PatternGrid(
                    enabled = !isLockedOut,
                    accentColor = MaterialTheme.colorScheme.primary,
                    surfaceColor = MaterialTheme.colorScheme.onSurface,
                    onDotHit = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) },
                    onTooShort = { error = "Connect at least 4 dots" },
                    onPattern = { encoded -> submitSecret(encoded) },
                )
                Spacer(Modifier.height(10.dp))
            }

            VaultAuthMode.PASSWORD -> {
                var showPw by remember { mutableStateOf(false) }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = entered,
                    onValueChange = { entered = it.take(64); error = null },
                    label = { Text(if (confirmStep && first == null) "Create password (4+ chars)" else "Enter password") },
                    singleLine = true,
                    enabled = !isLockedOut,
                    visualTransformation = if (showPw) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { submitSecret(entered) }),
                    trailingIcon = {
                        TextButton(onClick = { showPw = !showPw }) {
                            Text(if (showPw) "Hide" else "Show", style = MaterialTheme.typography.labelMedium)
                        }
                    },
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                )
                Spacer(Modifier.height(14.dp))
                PillButton(
                    text = if (confirmStep && first == null) "Continue" else "Unlock",
                    onClick = { submitSecret(entered) },
                    enabled = !isLockedOut && entered.length >= 4,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                )
            }
        }

        AnimatedVisibility(visible = onBiometricClick != null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(12.dp))
                PillButton(
                    text = "Unlock with biometrics",
                    onClick = { onBiometricClick?.invoke() },
                    icon = QtIcons.Shield,
                    secondary = true,
                )
            }
        }

        if (onForgotClick != null) {
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = onForgotClick) {
                Text("Forgot password / PIN?")
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun PatternGrid(
    enabled: Boolean,
    accentColor: Color,
    surfaceColor: Color,
    onDotHit: () -> Unit,
    onTooShort: () -> Unit,
    onPattern: (String) -> Unit,
) {
    val ex = LocalQtExtras.current
    var selectedNodes by remember { mutableStateOf<List<Int>>(emptyList()) }
    var dragPos by remember { mutableStateOf<Offset?>(null) }

    Box(
        Modifier
            .size(252.dp)
            .liquidGlass(RoundedCornerShape(28.dp), QtGlassIntensity.ELEVATED)
            .padding(16.dp)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                fun hitIndex(pos: Offset): Int? {
                    val stepX = size.width / 3f
                    val stepY = size.height / 3f
                    val radius = stepX * 0.36f
                    for (i in 0 until 9) {
                        val row = i / 3
                        val col = i % 3
                        val center = Offset((col + 0.5f) * stepX, (row + 0.5f) * stepY)
                        if (hypot(pos.x - center.x, pos.y - center.y) <= radius) return i
                    }
                    return null
                }

                fun addNode(idx: Int) {
                    if (idx in selectedNodes) return
                    val prev = selectedNodes.lastOrNull()
                    val nextList = selectedNodes.toMutableList()
                    if (prev != null) {
                        val r1 = prev / 3
                        val c1 = prev % 3
                        val r2 = idx / 3
                        val c2 = idx % 3
                        if ((r1 + r2) % 2 == 0 && (c1 + c2) % 2 == 0) {
                            val mid = ((r1 + r2) / 2) * 3 + ((c1 + c2) / 2)
                            if (mid !in nextList) nextList += mid
                        }
                    }
                    nextList += idx
                    selectedNodes = nextList
                    onDotHit()
                }

                detectDragGestures(
                    onDragStart = { start ->
                        selectedNodes = emptyList()
                        dragPos = start
                        hitIndex(start)?.let(::addNode)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        dragPos = change.position
                        hitIndex(change.position)?.let(::addNode)
                    },
                    onDragEnd = {
                        val drawn = selectedNodes
                        selectedNodes = emptyList()
                        dragPos = null
                        if (drawn.size >= 4) {
                            onPattern(drawn.joinToString("-"))
                        } else if (drawn.isNotEmpty()) {
                            onTooShort()
                        }
                    },
                    onDragCancel = {
                        selectedNodes = emptyList()
                        dragPos = null
                    },
                )
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val stepX = size.width / 3f
            val stepY = size.height / 3f
            fun centerOf(idx: Int): Offset {
                val r = idx / 3
                val c = idx % 3
                return Offset((c + 0.5f) * stepX, (r + 0.5f) * stepY)
            }

            for (i in 0 until selectedNodes.size - 1) {
                drawLine(
                    color = accentColor.copy(alpha = 0.85f),
                    start = centerOf(selectedNodes[i]),
                    end = centerOf(selectedNodes[i + 1]),
                    strokeWidth = 8.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
            val last = selectedNodes.lastOrNull()
            val tail = dragPos
            if (last != null && tail != null) {
                drawLine(
                    color = accentColor.copy(alpha = 0.55f),
                    start = centerOf(last),
                    end = tail,
                    strokeWidth = 6.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            for (idx in 0 until 9) {
                val c = centerOf(idx)
                val active = idx in selectedNodes
                if (active) {
                    drawCircle(
                        color = accentColor.copy(alpha = 0.25f),
                        radius = 22.dp.toPx(),
                        center = c,
                    )
                    drawCircle(
                        color = accentColor,
                        radius = 9.dp.toPx(),
                        center = c,
                    )
                } else {
                    drawCircle(
                        color = surfaceColor.copy(alpha = if (ex.isDark) 0.35f else 0.4f),
                        radius = 8.dp.toPx(),
                        center = c,
                    )
                }
            }
        }
    }
}

/** Shared recovery verification dialog using the encrypted Recovery Key or configured Security Question. */
@Composable
fun VaultRecoveryDialog(
    securityQuestion: String,
    hasRecoveryKey: Boolean,
    hasSecurityQuestion: Boolean,
    lockoutUntilMs: Long,
    onVerify: (String) -> Boolean,
    onRecovered: () -> Unit,
    onDismiss: () -> Unit,
) {
    var input by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val remainingSec = ((lockoutUntilMs - nowMs).coerceAtLeast(0L) + 999L) / 1000L
    val isLockedOut = remainingSec > 0L

    LaunchedEffect(lockoutUntilMs) {
        while (System.currentTimeMillis() < lockoutUntilMs) {
            nowMs = System.currentTimeMillis()
            delay(500L)
        }
        nowMs = System.currentTimeMillis()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Recover access") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val hint = when {
                    hasSecurityQuestion && hasRecoveryKey ->
                        "Answer your security question below or enter your 16-character recovery key."
                    hasSecurityQuestion ->
                        "Answer your security question to set a new lock."
                    hasRecoveryKey ->
                        "Enter the 16-character recovery key saved when you created your lock."
                    else -> "No recovery key or security question was set."
                }
                Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (hasSecurityQuestion) {
                    Text(
                        "Question: $securityQuestion",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                }
                if (hasRecoveryKey || hasSecurityQuestion) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it; error = null },
                        label = { Text(if (hasRecoveryKey && !hasSecurityQuestion) "Recovery key (XXXX-XXXX-XXXX-XXXX)" else "Recovery key or answer") },
                        singleLine = true,
                        enabled = !isLockedOut,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (isLockedOut) {
                    Text(
                        "Too many attempts · Try again in ${remainingSec}s",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                } else if (error != null) {
                    Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            if (hasRecoveryKey || hasSecurityQuestion) {
                TextButton(
                    enabled = !isLockedOut && input.isNotBlank(),
                    onClick = {
                        if (onVerify(input)) {
                            onRecovered()
                        } else {
                            error = "That recovery key or answer did not match"
                            input = ""
                        }
                    },
                ) { Text("Verify") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

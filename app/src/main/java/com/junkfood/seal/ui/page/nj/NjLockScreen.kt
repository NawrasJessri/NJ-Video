package com.junkfood.seal.ui.page.nj

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.junkfood.seal.R
import com.junkfood.seal.ui.common.HapticFeedback.slightHapticFeedback
import com.junkfood.seal.ui.component.NjAvatar
import com.junkfood.seal.ui.glass.GlassBackground
import com.junkfood.seal.ui.glass.blockTouches
import com.junkfood.seal.ui.glass.GlassIcon
import com.junkfood.seal.ui.glass.GlassPalette
import com.junkfood.seal.ui.glass.GlassTint
import com.junkfood.seal.ui.glass.LocalGlassColors
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import kotlinx.coroutines.launch

private const val PIN_LENGTH = 4

fun biometricAvailable(activity: FragmentActivity?): Boolean =
    activity != null &&
        BiometricManager.from(activity)
            .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
            BiometricManager.BIOMETRIC_SUCCESS

fun showBiometric(activity: FragmentActivity, title: String, onSuccess: () -> Unit) {
    val prompt =
        BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }
            },
        )
    val info =
        BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setNegativeButtonText(activity.getString(R.string.nj_use_pin))
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
            .build()
    prompt.authenticate(info)
}

/** Ganzseitige Sperre: PIN-Feld mit großen Glas-Tasten und Fingerabdruck. */
@Composable
fun NjLockScreen(onUnlocked: () -> Unit, forceBiometric: Boolean = false) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val useBio = (forceBiometric || NJ_LOCK_BIOMETRIC.getBoolean()) &&
        biometricAvailable(activity)
    val title = stringResource(R.string.nj_unlock)
    LaunchedEffect(Unit) {
        if (useBio) showBiometric(activity!!, title) { onUnlocked() }
    }
    GlassBackground(Modifier.blockTouches()) {
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            NjAvatar(size = 84.dp, modifier = Modifier.border(3.dp, GlassPalette.Gold, CircleShape))
            Spacer(Modifier.size(18.dp))
            var waitSeconds by remember { mutableStateOf(NjLock.lockoutSeconds()) }
            LaunchedEffect(waitSeconds > 0) {
                while (waitSeconds > 0) {
                    kotlinx.coroutines.delay(1000)
                    waitSeconds = NjLock.lockoutSeconds()
                }
            }
            if (waitSeconds > 0)
                Text(
                    stringResource(R.string.nj_pin_locked, waitSeconds),
                    color = Color(0xFFE0426B),
                    fontWeight = FontWeight.Bold,
                )
            PinPad(
                title = stringResource(R.string.nj_enter_pin),
                onComplete = { pin, reset, shake ->
                    if (NjLock.check(pin)) onUnlocked()
                    else {
                        waitSeconds = NjLock.lockoutSeconds()
                        shake()
                        reset()
                    }
                },
                extraKey =
                    if (useBio) {
                        {
                            Box(Modifier.clip(CircleShape).clickable { showBiometric(activity!!, title) { onUnlocked() } }) {
                                GlassIcon(Icons.Outlined.Fingerprint, GlassTint.Teal, size = 64.dp)
                            }
                        }
                    } else null,
            )
        }
    }
}

/** PIN-Eingabe mit Punkten und Ziffernblock (immer 1-2-3 von links nach rechts). */
@Composable
fun PinPad(
    title: String,
    onComplete: (pin: String, reset: () -> Unit, shake: () -> Unit) -> Unit,
    extraKey: (@Composable () -> Unit)? = null,
) {
    val c = LocalGlassColors.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    var pin by remember { mutableStateOf("") }
    val shakeAnim = remember { Animatable(0f) }
    val shake: () -> Unit = {
        scope.launch {
            for (x in listOf(18f, -18f, 12f, -12f, 6f, 0f)) shakeAnim.animateTo(x)
        }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Text(title, color = c.ink, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(
                Modifier.offset(x = shakeAnim.value.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                repeat(PIN_LENGTH) { i ->
                    Box(
                        Modifier.size(16.dp)
                            .clip(CircleShape)
                            .background(if (i < pin.length) GlassPalette.Gold else Color.Transparent)
                            .border(2.dp, if (i < pin.length) GlassPalette.Gold else c.inkSoft, CircleShape)
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("x", "0", "<"))
                    .forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                            row.forEach { key ->
                                Box(Modifier.size(68.dp), contentAlignment = Alignment.Center) {
                                    when (key) {
                                        "x" -> extraKey?.invoke()
                                        "<" ->
                                            Box(
                                                Modifier.size(64.dp).clip(CircleShape).clickable {
                                                    pin = pin.dropLast(1)
                                                },
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(Icons.AutoMirrored.Outlined.Backspace, null, tint = c.inkSoft)
                                            }
                                        else ->
                                            Box(
                                                Modifier.size(64.dp)
                                                    .clip(CircleShape)
                                                    .background(c.glassStrong)
                                                    .border(1.dp, c.stroke, CircleShape)
                                                    .clickable {
                                                        view.slightHapticFeedback()
                                                        if (pin.length < PIN_LENGTH) {
                                                            pin += key
                                                            if (pin.length == PIN_LENGTH)
                                                                onComplete(pin, { pin = "" }, shake)
                                                        }
                                                    },
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(key, color = c.ink, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                                            }
                                    }
                                }
                            }
                        }
                    }
            }
        }
    }
}

/** Dialog zum Festlegen einer neuen PIN (zweimal eingeben). */
@Composable
fun NjSetPinDialog(onDismiss: () -> Unit, onPinSet: () -> Unit) {
    var first by remember { mutableStateOf<String?>(null) }
    var mismatch by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LocalGlassColors.current.glassStrong,
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 8.dp)) {
                if (mismatch)
                    Text(stringResource(R.string.nj_pin_mismatch), color = Color(0xFFE0426B), fontWeight = FontWeight.Bold)
                PinPad(
                    title = stringResource(if (first == null) R.string.nj_new_pin else R.string.nj_repeat_pin),
                    onComplete = { pin, reset, shake ->
                        val f = first
                        if (f == null) {
                            first = pin
                            mismatch = false
                            reset()
                        } else if (f == pin) {
                            NjLock.setPin(pin)
                            onPinSet()
                        } else {
                            first = null
                            mismatch = true
                            shake()
                            reset()
                        }
                    },
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Dialog zur PIN-Abfrage (z. B. zum Verlassen des Kindermodus). */
@Composable
fun NjCheckPinDialog(onDismiss: () -> Unit, onSuccess: () -> Unit) {
    val activity = LocalContext.current as? FragmentActivity
    val title = stringResource(R.string.nj_enter_pin)
    val bio = NJ_LOCK_BIOMETRIC.getBoolean() && biometricAvailable(activity)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LocalGlassColors.current.glassStrong,
        text = {
            PinPad(
                title = title,
                onComplete = { pin, reset, shake ->
                    if (NjLock.check(pin)) onSuccess()
                    else {
                        shake()
                        reset()
                    }
                },
                extraKey =
                    if (bio) {
                        {
                            Box(Modifier.clip(CircleShape).clickable { showBiometric(activity!!, title, onSuccess) }) {
                                GlassIcon(Icons.Outlined.Fingerprint, GlassTint.Teal, size = 60.dp)
                            }
                        }
                    } else null,
            )
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

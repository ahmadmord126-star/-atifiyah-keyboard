package com.example.ime

import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.inputmethod.EditorInfo
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.KeyboardReturn
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Numbers
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.data.KeyboardLayer
import com.example.data.KeyboardLayout
import com.example.data.KeyboardSettings
import com.example.data.SpecialKeys
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.LocalKeyboardPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun CustomKeyboardView(
    layout: KeyboardLayout,
    allLayoutsCount: Int,
    layer: KeyboardLayer,
    settings: KeyboardSettings,
    imeAction: Int = EditorInfo.IME_ACTION_UNSPECIFIED,
    applyNavigationBarPadding: Boolean = true,
    onCommitText: (String) -> Unit,
    onBackspace: () -> Unit,
    onEnter: () -> Unit,
    onShiftCycle: () -> Unit,
    onSwitchLanguage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKeyboardPalette.current
    val context = LocalContext.current
    val keyHeight = settings.keyHeightMode.keyHeightDp.dp

    val displayRows = remember(layout, layer) {
        if (layer == KeyboardLayer.SYMBOLS) layout.symbolsRows else layout.rows
    }

    val containerModifier = modifier
        .fillMaxWidth()
        .background(palette.boardBackground)
        .then(if (applyNavigationBarPadding) Modifier.navigationBarsPadding() else Modifier)
        .padding(horizontal = 4.dp, vertical = 6.dp)

    // Always render key rows LTR to preserve the exact defined character matrices
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(
            modifier = containerModifier,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // Compact status bar strip showing active language & layer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (layer == KeyboardLayer.NORMAL) palette.accentSurface
                                else palette.shiftActiveSurface
                            )
                    )
                    Text(
                        text = layout.name,
                        color = palette.specialKeyText,
                        fontFamily = CairoFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = when (layer) {
                        KeyboardLayer.NORMAL -> if (allLayoutsCount > 1) "${allLayoutsCount} لغات" else "عادي"
                        KeyboardLayer.UPPER -> "أحرف كبيرة"
                        KeyboardLayer.SYMBOLS -> "أرقام ورموز"
                    },
                    color = if (layer == KeyboardLayer.NORMAL) palette.specialKeyText else palette.shiftActiveSurface,
                    fontFamily = CairoFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            displayRows.forEachIndexed { rowIndex, row ->
                val isControlRow = row.all { SpecialKeys.isSpecial(it) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(keyHeight),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    row.forEachIndexed { keyIndex, rawKey ->
                        when (rawKey) {
                            SpecialKeys.LANG_SWITCH -> {
                                SpecialActionKey(
                                    modifier = Modifier
                                        .weight(1.35f)
                                        .height(keyHeight)
                                        .testTag("ime_key_lang_switch"),
                                    icon = Icons.Rounded.Language,
                                    label = layout.shortLabel,
                                    contentDescription = "تبديل اللغة",
                                    backgroundColor = palette.specialKeySurface,
                                    pressedColor = palette.keyPressed,
                                    contentColor = palette.accentSurface,
                                    borderColor = palette.keyBorder,
                                    onTap = {
                                        triggerFeedback(context, settings, isSpecial = true)
                                        onSwitchLanguage()
                                    }
                                )
                            }

                            SpecialKeys.SHIFT -> {
                                val active = layer != KeyboardLayer.NORMAL
                                SpecialActionKey(
                                    modifier = Modifier
                                        .weight(1.35f)
                                        .height(keyHeight)
                                        .testTag("ime_key_shift"),
                                    icon = when (layer) {
                                        KeyboardLayer.SYMBOLS -> Icons.Rounded.Numbers
                                        else -> Icons.Rounded.ArrowUpward
                                    },
                                    label = when (layer) {
                                        KeyboardLayer.NORMAL -> "SHIFT"
                                        KeyboardLayer.UPPER -> "ABC"
                                        KeyboardLayer.SYMBOLS -> "123"
                                    },
                                    contentDescription = "تبديل الحالة والأرقام",
                                    backgroundColor = if (active) palette.shiftActiveSurface else palette.specialKeySurface,
                                    pressedColor = palette.keyPressed,
                                    contentColor = if (active) palette.shiftActiveText else palette.specialKeyText,
                                    borderColor = if (active) palette.shiftActiveSurface else palette.keyBorder,
                                    onTap = {
                                        triggerFeedback(context, settings, isSpecial = true)
                                        onShiftCycle()
                                    }
                                )
                            }

                            SpecialKeys.SPACE -> {
                                SpaceKey(
                                    modifier = Modifier
                                        .weight(3.8f)
                                        .height(keyHeight)
                                        .testTag("ime_key_space"),
                                    languageName = layout.name,
                                    backgroundColor = palette.keySurface,
                                    pressedColor = palette.keyPressed,
                                    contentColor = palette.specialKeyText,
                                    borderColor = palette.keyBorder,
                                    onTap = {
                                        triggerFeedback(context, settings, isSpecial = false)
                                        onCommitText(" ")
                                    }
                                )
                            }

                            SpecialKeys.BACKSPACE -> {
                                RepeatingBackspaceKey(
                                    modifier = Modifier
                                        .weight(1.45f)
                                        .height(keyHeight)
                                        .testTag("ime_key_backspace"),
                                    backgroundColor = palette.specialKeySurface,
                                    pressedColor = palette.keyPressed,
                                    contentColor = palette.keyText,
                                    borderColor = palette.keyBorder,
                                    onDelete = {
                                        triggerFeedback(context, settings, isSpecial = true)
                                        onBackspace()
                                    }
                                )
                            }

                            SpecialKeys.ENTER -> {
                                val enterIcon = when (imeAction) {
                                    EditorInfo.IME_ACTION_SEARCH -> Icons.Rounded.Search
                                    EditorInfo.IME_ACTION_SEND -> Icons.AutoMirrored.Rounded.Send
                                    EditorInfo.IME_ACTION_DONE -> Icons.Rounded.Done
                                    else -> Icons.AutoMirrored.Rounded.KeyboardReturn
                                }
                                SpecialActionKey(
                                    modifier = Modifier
                                        .weight(1.55f)
                                        .height(keyHeight)
                                        .testTag("ime_key_enter"),
                                    icon = enterIcon,
                                    label = null,
                                    contentDescription = "إدخال",
                                    backgroundColor = palette.accentSurface,
                                    pressedColor = palette.accentSurface.copy(alpha = 0.78f),
                                    contentColor = palette.accentText,
                                    borderColor = palette.accentSurface,
                                    onTap = {
                                        triggerFeedback(context, settings, isSpecial = true)
                                        onEnter()
                                    }
                                )
                            }

                            else -> {
                                val displayKey = if (layer == KeyboardLayer.UPPER) {
                                    rawKey.uppercase(Locale.ROOT)
                                } else {
                                    rawKey
                                }
                                CharacterKey(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(keyHeight)
                                        .then(
                                            if (!isControlRow) Modifier.testTag("ime_key_${rowIndex}_$keyIndex")
                                            else Modifier
                                        ),
                                    label = displayKey,
                                    showPreview = settings.showKeyPreview,
                                    backgroundColor = palette.keySurface,
                                    pressedColor = palette.keyPressed,
                                    contentColor = palette.keyText,
                                    borderColor = palette.keyBorder,
                                    previewBg = palette.accentSurface,
                                    previewText = palette.accentText,
                                    onTap = {
                                        triggerFeedback(context, settings, isSpecial = false)
                                        onCommitText(displayKey)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CharacterKey(
    label: String,
    showPreview: Boolean,
    backgroundColor: Color,
    pressedColor: Color,
    contentColor: Color,
    borderColor: Color,
    previewBg: Color,
    previewText: Color,
    onTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isPressed by remember { mutableStateOf(false) }
    val bg by animateColorAsState(
        targetValue = if (isPressed) pressedColor else backgroundColor,
        animationSpec = tween(70),
        label = "key_bg"
    )
    val fontSize = when {
        label.length >= 3 -> 13.sp
        label.length == 2 -> 16.sp
        else -> 19.sp
    }

    Box(
        modifier = modifier
            .zIndex(if (isPressed) 10f else 0f)
            .pointerInput(label, onTap) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    isPressed = true
                    val up = waitForUpOrCancellation()
                    isPressed = false
                    if (up != null) {
                        onTap()
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(9.dp))
                .background(bg)
                .border(0.75.dp, borderColor, RoundedCornerShape(9.dp)),
            contentAlignment = Alignment.Center
        ) {
            // Use system FontFamily.Default so rare Unicode scripts always render via system fallback
            Text(
                text = label,
                color = contentColor,
                fontFamily = FontFamily.Default,
                fontSize = fontSize,
                fontWeight = FontWeight.Normal,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false
            )
        }

        if (isPressed && showPreview) {
            Box(
                modifier = Modifier
                    .offset { IntOffset(0, -145) }
                    .size(width = 48.dp, height = 52.dp)
                    .shadow(8.dp, RoundedCornerShape(12.dp))
                    .clip(RoundedCornerShape(12.dp))
                    .background(previewBg),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = previewText,
                    fontFamily = FontFamily.Default,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun SpecialActionKey(
    icon: ImageVector,
    label: String?,
    contentDescription: String,
    backgroundColor: Color,
    pressedColor: Color,
    contentColor: Color,
    borderColor: Color,
    onTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isPressed by remember { mutableStateOf(false) }
    val bg by animateColorAsState(
        targetValue = if (isPressed) pressedColor else backgroundColor,
        animationSpec = tween(70),
        label = "special_bg"
    )

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(bg)
            .border(0.75.dp, borderColor, RoundedCornerShape(9.dp))
            .pointerInput(onTap) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    isPressed = true
                    val up = waitForUpOrCancellation()
                    isPressed = false
                    if (up != null) onTap()
                }
            },
        contentAlignment = Alignment.Center
    ) {
        if (label != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 3.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = contentColor,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(2.dp))
                Text(
                    text = label,
                    color = contentColor,
                    fontFamily = CairoFontFamily,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        } else {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = contentColor,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun SpaceKey(
    languageName: String,
    backgroundColor: Color,
    pressedColor: Color,
    contentColor: Color,
    borderColor: Color,
    onTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isPressed by remember { mutableStateOf(false) }
    val bg by animateColorAsState(
        targetValue = if (isPressed) pressedColor else backgroundColor,
        animationSpec = tween(70),
        label = "space_bg"
    )

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(bg)
            .border(0.75.dp, borderColor, RoundedCornerShape(9.dp))
            .pointerInput(onTap) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    isPressed = true
                    val up = waitForUpOrCancellation()
                    isPressed = false
                    if (up != null) onTap()
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = languageName,
            color = contentColor,
            fontFamily = CairoFontFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
    }
}

@Composable
private fun RepeatingBackspaceKey(
    backgroundColor: Color,
    pressedColor: Color,
    contentColor: Color,
    borderColor: Color,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isPressed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val bg by animateColorAsState(
        targetValue = if (isPressed) pressedColor else backgroundColor,
        animationSpec = tween(70),
        label = "bs_bg"
    )

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(bg)
            .border(0.75.dp, borderColor, RoundedCornerShape(9.dp))
            .pointerInput(onDelete) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    isPressed = true
                    onDelete()
                    val repeatJob = scope.launch {
                        delay(380L)
                        while (isPressed) {
                            onDelete()
                            delay(60L)
                        }
                    }
                    waitForUpOrCancellation()
                    isPressed = false
                    repeatJob.cancel()
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.Backspace,
            contentDescription = "حذف",
            tint = contentColor,
            modifier = Modifier.size(20.dp)
        )
    }
}

private fun triggerFeedback(context: Context, settings: KeyboardSettings, isSpecial: Boolean) {
    if (settings.hapticFeedback) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator?.hasVibrator() == true) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val duration = if (isSpecial) 18L else 12L
                    vibrator.vibrate(VibrationEffect.createOneShot(duration, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(14L)
                }
            }
        } catch (_: SecurityException) {
        } catch (_: Exception) {
        }
    }

    if (settings.soundFeedback) {
        try {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            val soundEffect = if (isSpecial) AudioManager.FX_KEYPRESS_SPACEBAR else AudioManager.FX_KEY_CLICK
            audioManager?.playSoundEffect(soundEffect, -1f)
        } catch (_: Exception) {
        }
    }
}

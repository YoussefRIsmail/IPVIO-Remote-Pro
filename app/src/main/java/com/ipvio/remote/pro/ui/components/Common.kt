package com.ipvio.remote.pro.ui.components

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.ipvio.remote.pro.ui.theme.IpvioColors
import com.ipvio.remote.pro.ui.theme.IpvioRadius
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object Haptics {
    private fun vibrator(context: Context): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    fun tick(context: Context, enabled: Boolean) {
        if (!enabled) return
        runCatching {
            val vib = vibrator(context) ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                vib.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createOneShot(14L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(14L)
            }
        }
    }

    fun heavy(context: Context, enabled: Boolean) {
        if (!enabled) return
        runCatching {
            val vib = vibrator(context) ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                vib.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK))
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createOneShot(28L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(28L)
            }
        }
    }
}

/** Wraps technical strings (IPs, ports, PINs, latency) in LRI..PDI isolates so RTL Arabic never flips octets. */
fun ltrIsolate(text: String): String = "\u2066$text\u2069"

fun formatSeconds(sec: Long): String {
    val total = sec.coerceAtLeast(0L)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) String.format("%d:%02d:%02d", h, m, s)
    else String.format("%02d:%02d", m, s)
}

@Composable
fun StatusDot(color: Color, size: Dp = 8.dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(IpvioRadius.Card),
        color = IpvioColors.Surface,
        border = BorderStroke(1.dp, IpvioColors.Hairline)
    ) {
        Column(
            modifier = Modifier.padding(padding),
            content = content
        )
    }
}

/**
 * Tactile remote button supporting:
 * - Single tap (`onTap`)
 * - Hold-to-repeat while finger stays pressed (`autoRepeat = true`, great for D-Pad & Volume/Channel)
 * - Or distinct long-press action (`onLongPress`, great for OK hold / Colour button customization)
 */
@Composable
fun TactileRemoteSurface(
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    containerColor: Color = IpvioColors.SurfaceRaised,
    pressedColor: Color = IpvioColors.AccentTint,
    borderColor: Color = IpvioColors.Hairline,
    hapticsEnabled: Boolean = true,
    autoRepeat: Boolean = false,
    onTap: () -> Unit,
    onLongPress: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isPressed by remember { mutableStateOf(false) }
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnLongPress by rememberUpdatedState(onLongPress)

    Box(
        modifier = modifier
            .clip(shape)
            .background(if (isPressed) pressedColor else containerColor)
            .pointerInput(autoRepeat, hapticsEnabled) {
                detectTapGestures(
                    onPress = {
                        isPressed = true
                        Haptics.tick(context, hapticsEnabled)
                        var longHandled = false
                        val repeatJob = scope.launch {
                            delay(420L)
                            if (autoRepeat) {
                                longHandled = true
                                while (true) {
                                    Haptics.tick(context, hapticsEnabled)
                                    currentOnTap()
                                    delay(115L)
                                }
                            } else if (currentOnLongPress != null) {
                                longHandled = true
                                Haptics.heavy(context, hapticsEnabled)
                                currentOnLongPress?.invoke()
                            }
                        }
                        val released = tryAwaitRelease()
                        repeatJob.cancel()
                        isPressed = false
                        if (released && !longHandled) {
                            currentOnTap()
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = shape,
            color = Color.Transparent,
            border = BorderStroke(1.dp, if (isPressed) IpvioColors.Accent else borderColor)
        ) {
            Box(contentAlignment = Alignment.Center, content = content)
        }
    }
}

@Composable
fun PosterThumbnail(
    url: String,
    title: String,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(IpvioColors.SurfaceRaised, IpvioColors.Background)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = title.trim().take(2).uppercase(),
            color = IpvioColors.TextMuted,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Clip
        )
        if (url.isNotBlank()) {
            AsyncImage(
                model = url,
                contentDescription = title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }
    }
}

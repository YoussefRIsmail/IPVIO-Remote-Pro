package com.ipvio.remote.pro.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.ipvio.remote.pro.data.ColourKeyPresets
import com.ipvio.remote.pro.data.ColourKeySlot
import com.ipvio.remote.pro.data.RemoteKey
import com.ipvio.remote.pro.ui.components.Haptics
import com.ipvio.remote.pro.ui.components.StatusDot
import com.ipvio.remote.pro.ui.components.TactileRemoteSurface
import com.ipvio.remote.pro.ui.components.formatSeconds
import com.ipvio.remote.pro.ui.theme.IpvioColors
import com.ipvio.remote.pro.vm.UiState
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun RemoteScreen(
    state: UiState,
    onKey: (key: RemoteKey, hold: Boolean) -> Unit,
    onPlayPause: () -> Unit,
    onSkip: (deltaSec: Int) -> Unit,
    onControl: (cmd: String, value: String) -> Unit,
    onToggleTouchpad: () -> Unit,
    onSetSleepTimer: (Int) -> Unit,
    onSetSleepTimerSeconds: (Int) -> Unit = { onSetSleepTimer(it / 60) },
    onAssignColourKey: (colourIndex: Int, hold: Boolean, wireValue: String) -> Unit,
    onGoConnect: () -> Unit
) {
    val isAr = state.isAr
    var editingColourIdx by remember { mutableStateOf<Int?>(null) }
    var showSleepDialog by remember { mutableStateOf(false) }

    if (showSleepDialog) {
        val pb = state.playback
        val remainingVodSec = if (pb.active && !pb.live && pb.durSec > pb.posSec) {
            (pb.durSec - pb.posSec).coerceAtLeast(10L).toInt()
        } else 0
        SleepTimerDialog(
            isAr = isAr,
            currentMinutes = state.sleepMinutesLeft,
            remainingVodSeconds = remainingVodSec,
            onSelect = {
                onSetSleepTimer(it)
                showSleepDialog = false
            },
            onSelectEndOfMedia = { sec ->
                onSetSleepTimerSeconds(sec)
                showSleepDialog = false
            },
            onDismiss = { showSleepDialog = false }
        )
    }

    editingColourIdx?.let { cIdx ->
        val pair = state.colourKeys.slotPair(cIdx)
        val (cName, cColor, rKey) = colourMeta(cIdx, isAr)
        ColourKeyEditorDialog(
            colourName = cName,
            colour = cColor,
            tapSlot = pair.first,
            holdSlot = pair.second,
            isAr = isAr,
            onTriggerHold = {
                onKey(rKey, true)
                editingColourIdx = null
            },
            onAssign = { isHold, wire ->
                onAssignColourKey(cIdx, isHold, wire)
            },
            onDismiss = { editingColourIdx = null }
        )
    }

    if (!state.isConnected) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = IpvioColors.Surface,
                border = BorderStroke(1.dp, IpvioColors.Hairline)
            ) {
                Column(
                    modifier = Modifier.padding(26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SettingsRemote,
                        contentDescription = null,
                        tint = IpvioColors.Accent,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = if (isAr) "غير متصل بتلفزيون حالياً" else "Not connected to a TV",
                        color = IpvioColors.TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (isAr)
                            "افتح تبويب الاتصال للبحث التلقائي عبر الـ Wi-Fi أو مسح رمز QR"
                        else
                            "Scan your Wi-Fi or scan the TV QR code to control IPVIO instantly",
                        color = IpvioColors.TextSecondary,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(18.dp))
                    Button(
                        onClick = onGoConnect,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = IpvioColors.Accent,
                            contentColor = IpvioColors.FocusInk
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isAr) "الاتصال بالتلفزيون" else "Connect to TV",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Live Playback + Draggable VOD Seek Scrubber + Mode Toggle + Sleep Timer Card
        NowPlayingHeaderCard(
            state = state,
            onSkip = onSkip,
            onStop = { onControl("stop", "") },
            onToggleTouchpad = onToggleTouchpad,
            onOpenSleep = { showSleepDialog = true }
        )

        // 2. Quick TV Sections Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuickNavPill(if (isAr) "مباشر" else "Live", Icons.Rounded.LiveTv, state.hapticsEnabled) {
                onKey(RemoteKey.LIVE, false)
            }
            QuickNavPill(if (isAr) "الدليل" else "Guide", Icons.AutoMirrored.Rounded.EventNote, state.hapticsEnabled) {
                onKey(RemoteKey.GUIDE, false)
            }
            QuickNavPill(if (isAr) "أفلام" else "Movies", Icons.Rounded.Movie, state.hapticsEnabled) {
                onKey(RemoteKey.MOVIES, false)
            }
            QuickNavPill(if (isAr) "مسلسلات" else "Series", Icons.Rounded.VideoLibrary, state.hapticsEnabled) {
                onKey(RemoteKey.SERIES, false)
            }
            QuickNavPill(if (isAr) "الرياضة" else "Sports", Icons.Rounded.SportsSoccer, state.hapticsEnabled) {
                onKey(RemoteKey.SPORT, false)
            }
        }

        // 3. Main Physical Remote Layout — Strictly forced LTR so Left/Right & VOL/CH & Transport NEVER mirror in RTL
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Top action row: Back | Play/Pause | Mute | Stop (100% verified working IPVIO server commands)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RoundActionButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        label = if (isAr) "رجوع" else "Back",
                        hapticsEnabled = state.hapticsEnabled,
                        onTap = { onKey(RemoteKey.BACK, false) },
                        onLongPress = { onKey(RemoteKey.BACK, true) }
                    )
                    RoundActionButton(
                        icon = if (state.playback.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        label = if (state.playback.playing) {
                            if (isAr) "إيقاف مؤقت" else "Pause"
                        } else {
                            if (isAr) "تشغيل" else "Play"
                        },
                        hapticsEnabled = state.hapticsEnabled,
                        onTap = onPlayPause
                    )
                    var muteHighlighted by remember { mutableStateOf(false) }
                    RoundActionButton(
                        icon = Icons.AutoMirrored.Rounded.VolumeOff,
                        label = if (isAr) "كتم" else "Mute",
                        hapticsEnabled = state.hapticsEnabled,
                        highlighted = muteHighlighted,
                        onTap = {
                            muteHighlighted = !muteHighlighted
                            onKey(RemoteKey.MUTE, false)
                        }
                    )
                    RoundActionButton(
                        icon = Icons.Rounded.Stop,
                        label = if (isAr) "إنهاء البث" else "Stop",
                        hapticsEnabled = state.hapticsEnabled,
                        onTap = { onControl("stop", "") }
                    )
                }

                // Middle Zone: Slim VOL Rocker | D-Pad or Touchpad | Slim CH Rocker
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    SlimVerticalRocker(
                        topIcon = Icons.Rounded.Add,
                        centerLabel = "VOL",
                        bottomIcon = Icons.Rounded.Remove,
                        muteIcon = Icons.AutoMirrored.Rounded.VolumeOff,
                        hapticsEnabled = state.hapticsEnabled,
                        onTop = { onControl("vol", "1") },
                        onCenter = { onKey(RemoteKey.MUTE, false) },
                        onBottom = { onControl("vol", "-1") }
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (state.touchpadMode) {
                            SwipeTouchpadPad(
                                isAr = isAr,
                                hapticsEnabled = state.hapticsEnabled,
                                onKey = onKey
                            )
                        } else {
                            CircularDpad(
                                hapticsEnabled = state.hapticsEnabled,
                                onKey = onKey
                            )
                        }
                    }

                    SlimVerticalRocker(
                        topIcon = Icons.Rounded.KeyboardArrowUp,
                        centerLabel = "CH",
                        bottomIcon = Icons.Rounded.KeyboardArrowDown,
                        muteIcon = null,
                        hapticsEnabled = state.hapticsEnabled,
                        onTop = { onKey(RemoteKey.CH_UP, false) },
                        onCenter = { onKey(RemoteKey.GUIDE, false) },
                        onBottom = { onKey(RemoteKey.CH_DOWN, false) }
                    )
                }

                Spacer(Modifier.height(2.dp))

                // Transport Bar: -30s | -10s | Play/Pause (58dp) | +10s | +30s (Verified /api/ctl?c=skip&v=-30|-10|10|30)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = IpvioColors.Surface,
                    border = BorderStroke(1.dp, IpvioColors.Hairline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TransportChip("-30s", state.hapticsEnabled) { onSkip(-30) }
                        TransportChip("-10s", state.hapticsEnabled) { onSkip(-10) }
                        TactileRemoteSurface(
                            modifier = Modifier.size(58.dp),
                            shape = CircleShape,
                            containerColor = IpvioColors.AccentTint,
                            borderColor = IpvioColors.Accent,
                            hapticsEnabled = state.hapticsEnabled,
                            onTap = onPlayPause
                        ) {
                            Icon(
                                imageVector = if (state.playback.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = "Play/Pause",
                                tint = IpvioColors.Accent,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        TransportChip("+10s", state.hapticsEnabled) { onSkip(10) }
                        TransportChip("+30s", state.hapticsEnabled) { onSkip(30) }
                    }
                }
            }
        }

        // 4. Four Programmable Colour Keys (Red, Green, Yellow, Blue) with live labels & long-press editor
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = IpvioColors.Surface,
            border = BorderStroke(1.dp, IpvioColors.Hairline)
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isAr) "الأزرار الملونة الذكية" else "Smart Colour Keys",
                        color = IpvioColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (isAr) "ضغطة مطوّلة للتخصيص" else "Long-press to customize",
                        color = IpvioColors.TextMuted,
                        fontSize = 11.sp
                    )
                }
                Spacer(Modifier.height(8.dp))
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (idx in 0..3) {
                            val (_, color, rKey) = colourMeta(idx, isAr)
                            val slotPair = state.colourKeys.slotPair(idx)
                            val label = ColourKeyPresets.labelFor(slotPair.first, isAr)
                            val holdAssigned = slotPair.second.value != "none"
                            ColourKeyButton(
                                modifier = Modifier.weight(1f),
                                color = color,
                                label = label,
                                holdSubLabel = if (holdAssigned) ColourKeyPresets.labelFor(slotPair.second, isAr) else null,
                                hapticsEnabled = state.hapticsEnabled,
                                onTap = { onKey(rKey, false) },
                                onLongPress = { editingColourIdx = idx }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NowPlayingHeaderCard(
    state: UiState,
    onSkip: (Int) -> Unit,
    onStop: () -> Unit,
    onToggleTouchpad: () -> Unit,
    onOpenSleep: () -> Unit
) {
    val isAr = state.isAr
    val pb = state.playback
    var isDraggingSlider by remember { mutableStateOf(false) }
    var dragPosSec by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(pb.posSec, isDraggingSlider) {
        if (!isDraggingSlider) {
            dragPosSec = pb.posSec.toFloat()
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = IpvioColors.Surface,
        border = BorderStroke(1.dp, IpvioColors.Hairline)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusDot(
                    color = if (pb.active) IpvioColors.Accent else IpvioColors.TextMuted,
                    size = 8.dp
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (pb.active && pb.title.isNotBlank()) pb.title
                        else if (isAr) "جاهز للتحكم في التلفزيون" else "TV Ready",
                        color = IpvioColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (pb.active) {
                        val shownSec = if (isDraggingSlider) dragPosSec.toLong() else pb.posSec
                        val sub = if (pb.live) {
                            if (isAr) "بث مباشر • LIVE" else "LIVE Broadcast"
                        } else if (pb.durSec > 0) {
                            "${formatSeconds(shownSec)} / ${formatSeconds(pb.durSec)}"
                        } else ""
                        if (sub.isNotEmpty()) {
                            Text(text = sub, color = IpvioColors.AccentSoft, fontSize = 11.sp)
                        }
                    }
                }

                // Sleep timer pill
                Surface(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onOpenSleep() },
                    shape = CircleShape,
                    color = if (state.sleepMinutesLeft > 0) IpvioColors.AccentTint else IpvioColors.SurfaceRaised,
                    border = BorderStroke(1.dp, if (state.sleepMinutesLeft > 0) IpvioColors.Accent else IpvioColors.Hairline)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bedtime,
                            contentDescription = "Sleep",
                            tint = if (state.sleepMinutesLeft > 0) IpvioColors.Accent else IpvioColors.TextSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                        if (state.sleepMinutesLeft > 0) {
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "${state.sleepMinutesLeft}m",
                                color = IpvioColors.Accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(Modifier.width(6.dp))

                // D-Pad <-> Touchpad toggle pill
                Surface(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onToggleTouchpad() },
                    shape = CircleShape,
                    color = if (state.touchpadMode) IpvioColors.AccentTint else IpvioColors.SurfaceRaised,
                    border = BorderStroke(1.dp, if (state.touchpadMode) IpvioColors.Accent else IpvioColors.Hairline)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (state.touchpadMode) Icons.Rounded.TouchApp else Icons.Rounded.Gamepad,
                            contentDescription = null,
                            tint = if (state.touchpadMode) IpvioColors.Accent else IpvioColors.TextSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (state.touchpadMode) {
                                if (isAr) "لمس" else "Touch"
                            } else {
                                "D-Pad"
                            },
                            color = if (state.touchpadMode) IpvioColors.Accent else IpvioColors.TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                if (pb.active) {
                    Spacer(Modifier.width(4.dp))
                    IconButton(onClick = onStop, modifier = Modifier.size(30.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.StopCircle,
                            contentDescription = "Stop",
                            tint = IpvioColors.Danger,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Draggable VOD timeline scrubber (strictly LTR so 00:00 is always on left and end is on right!)
            if (pb.active && !pb.live && pb.durSec > 0) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Slider(
                        value = dragPosSec.coerceIn(0f, pb.durSec.toFloat()),
                        onValueChange = {
                            isDraggingSlider = true
                            dragPosSec = it
                        },
                        onValueChangeFinished = {
                            val target = dragPosSec.roundToInt()
                            val delta = (target - pb.posSec.toInt())
                            isDraggingSlider = false
                            if (abs(delta) >= 2) {
                                onSkip(delta)
                            }
                        },
                        valueRange = 0f..pb.durSec.toFloat(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(26.dp),
                        colors = SliderDefaults.colors(
                            thumbColor = IpvioColors.Accent,
                            activeTrackColor = IpvioColors.Accent,
                            inactiveTrackColor = IpvioColors.SurfaceOverlayStrong
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun CircularDpad(
    hapticsEnabled: Boolean,
    onKey: (RemoteKey, Boolean) -> Unit
) {
    Box(
        modifier = Modifier
            .size(214.dp)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    listOf(IpvioColors.SurfaceRaised, IpvioColors.Surface)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = CircleShape,
            color = Color.Transparent,
            border = BorderStroke(1.5.dp, IpvioColors.Hairline)
        ) {}

        // UP
        DpadDirectionButton(
            icon = Icons.Rounded.KeyboardArrowUp,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 8.dp),
            hapticsEnabled = hapticsEnabled,
            onStep = { onKey(RemoteKey.UP, false) }
        )
        // DOWN
        DpadDirectionButton(
            icon = Icons.Rounded.KeyboardArrowDown,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 8.dp),
            hapticsEnabled = hapticsEnabled,
            onStep = { onKey(RemoteKey.DOWN, false) }
        )
        // LEFT
        DpadDirectionButton(
            icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 8.dp),
            hapticsEnabled = hapticsEnabled,
            onStep = { onKey(RemoteKey.LEFT, false) }
        )
        // RIGHT
        DpadDirectionButton(
            icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 8.dp),
            hapticsEnabled = hapticsEnabled,
            onStep = { onKey(RemoteKey.RIGHT, false) }
        )

        // CENTER OK
        TactileRemoteSurface(
            modifier = Modifier.size(76.dp),
            shape = CircleShape,
            containerColor = IpvioColors.AccentTint,
            borderColor = IpvioColors.Accent,
            hapticsEnabled = hapticsEnabled,
            onTap = { onKey(RemoteKey.OK, false) },
            onLongPress = { onKey(RemoteKey.OK, true) }
        ) {
            Text(
                text = "OK",
                color = IpvioColors.TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
private fun DpadDirectionButton(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    hapticsEnabled: Boolean,
    onStep: () -> Unit
) {
    TactileRemoteSurface(
        modifier = modifier.size(56.dp),
        shape = CircleShape,
        containerColor = Color.Transparent,
        borderColor = Color.Transparent,
        hapticsEnabled = hapticsEnabled,
        autoRepeat = true,
        onTap = onStep
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = IpvioColors.TextPrimary,
            modifier = Modifier.size(32.dp)
        )
    }
}

@Composable
private fun SwipeTouchpadPad(
    isAr: Boolean,
    hapticsEnabled: Boolean,
    onKey: (RemoteKey, Boolean) -> Unit
) {
    val context = LocalContext.current
    var accumX by remember { mutableFloatStateOf(0f) }
    var accumY by remember { mutableFloatStateOf(0f) }
    val stepPx = 72f

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(214.dp)
            .pointerInput(hapticsEnabled) {
                detectTapGestures(
                    onTap = {
                        Haptics.tick(context, hapticsEnabled)
                        onKey(RemoteKey.OK, false)
                    },
                    onLongPress = {
                        Haptics.heavy(context, hapticsEnabled)
                        onKey(RemoteKey.OK, true)
                    }
                )
            }
            .pointerInput(hapticsEnabled) {
                detectDragGestures(
                    onDragStart = {
                        accumX = 0f
                        accumY = 0f
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        accumX += dragAmount.x
                        accumY += dragAmount.y
                        if (abs(accumX) >= stepPx || abs(accumY) >= stepPx) {
                            if (abs(accumX) > abs(accumY)) {
                                val dir = if (accumX > 0) RemoteKey.RIGHT else RemoteKey.LEFT
                                Haptics.tick(context, hapticsEnabled)
                                onKey(dir, false)
                            } else {
                                val dir = if (accumY > 0) RemoteKey.DOWN else RemoteKey.UP
                                Haptics.tick(context, hapticsEnabled)
                                onKey(dir, false)
                            }
                            accumX = 0f
                            accumY = 0f
                        }
                    }
                )
            },
        shape = RoundedCornerShape(26.dp),
        color = IpvioColors.SurfaceRaised,
        border = BorderStroke(1.5.dp, IpvioColors.Accent.copy(alpha = 0.5f))
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Rounded.TouchApp,
                    contentDescription = null,
                    tint = IpvioColors.Accent.copy(alpha = 0.65f),
                    modifier = Modifier.size(34.dp)
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (isAr) "اسحب للتنقل • المس لـ OK" else "Swipe to move • Tap for OK",
                    color = IpvioColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = if (isAr) "ضغطة مطوّلة = OK مطوّل" else "Long-press = Hold OK",
                    color = IpvioColors.TextMuted,
                    fontSize = 10.sp
                )
            }
        }
    }
}

@Composable
fun SlimVerticalRocker(
    topIcon: ImageVector,
    centerLabel: String,
    bottomIcon: ImageVector,
    muteIcon: ImageVector?,
    hapticsEnabled: Boolean,
    onTop: () -> Unit,
    onCenter: () -> Unit,
    onBottom: () -> Unit
) {
    Surface(
        modifier = Modifier
            .width(56.dp)
            .height(198.dp),
        shape = RoundedCornerShape(28.dp),
        color = IpvioColors.Surface,
        border = BorderStroke(1.dp, IpvioColors.Hairline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            TactileRemoteSurface(
                modifier = Modifier.size(46.dp),
                shape = CircleShape,
                containerColor = IpvioColors.SurfaceRaised,
                hapticsEnabled = hapticsEnabled,
                autoRepeat = true,
                onTap = onTop
            ) {
                Icon(topIcon, contentDescription = null, tint = IpvioColors.TextPrimary)
            }

            TactileRemoteSurface(
                modifier = Modifier.size(42.dp),
                shape = CircleShape,
                containerColor = Color.Transparent,
                borderColor = Color.Transparent,
                hapticsEnabled = hapticsEnabled,
                onTap = onCenter
            ) {
                if (muteIcon != null) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(centerLabel, color = IpvioColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Icon(muteIcon, contentDescription = null, tint = IpvioColors.TextSecondary, modifier = Modifier.size(14.dp))
                    }
                } else {
                    Text(centerLabel, color = IpvioColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            TactileRemoteSurface(
                modifier = Modifier.size(46.dp),
                shape = CircleShape,
                containerColor = IpvioColors.SurfaceRaised,
                hapticsEnabled = hapticsEnabled,
                autoRepeat = true,
                onTap = onBottom
            ) {
                Icon(bottomIcon, contentDescription = null, tint = IpvioColors.TextPrimary)
            }
        }
    }
}

@Composable
private fun RoundActionButton(
    icon: ImageVector,
    label: String,
    hapticsEnabled: Boolean,
    size: Dp = 48.dp,
    highlighted: Boolean = false,
    onTap: () -> Unit,
    onLongPress: (() -> Unit)? = null
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        TactileRemoteSurface(
            modifier = Modifier.size(size),
            shape = CircleShape,
            containerColor = if (highlighted) IpvioColors.AccentTint else IpvioColors.Surface,
            borderColor = if (highlighted) IpvioColors.Accent else IpvioColors.Hairline,
            hapticsEnabled = hapticsEnabled,
            onTap = onTap,
            onLongPress = onLongPress
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = if (highlighted) IpvioColors.Accent else IpvioColors.TextPrimary,
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            color = if (highlighted) IpvioColors.Accent else IpvioColors.TextSecondary,
            fontSize = 11.sp
        )
    }
}

@Composable
private fun TransportChip(
    label: String,
    hapticsEnabled: Boolean,
    onTap: () -> Unit
) {
    TactileRemoteSurface(
        modifier = Modifier
            .width(54.dp)
            .height(38.dp),
        shape = RoundedCornerShape(12.dp),
        containerColor = IpvioColors.SurfaceRaised,
        hapticsEnabled = hapticsEnabled,
        autoRepeat = true,
        onTap = onTap
    ) {
        Text(
            text = label,
            color = IpvioColors.TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun QuickNavPill(
    label: String,
    icon: ImageVector,
    hapticsEnabled: Boolean,
    onTap: () -> Unit
) {
    TactileRemoteSurface(
        modifier = Modifier.height(36.dp),
        shape = CircleShape,
        containerColor = IpvioColors.Surface,
        hapticsEnabled = hapticsEnabled,
        onTap = onTap
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = IpvioColors.Accent, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(6.dp))
            Text(text = label, color = IpvioColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun ColourKeyButton(
    modifier: Modifier = Modifier,
    color: Color,
    label: String,
    holdSubLabel: String?,
    hapticsEnabled: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit
) {
    TactileRemoteSurface(
        modifier = modifier.height(56.dp),
        shape = RoundedCornerShape(14.dp),
        containerColor = color.copy(alpha = 0.14f),
        pressedColor = color.copy(alpha = 0.30f),
        borderColor = color.copy(alpha = 0.55f),
        hapticsEnabled = hapticsEnabled,
        onTap = onTap,
        onLongPress = onLongPress
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .width(22.dp)
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                color = IpvioColors.TextPrimary,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!holdSubLabel.isNullOrBlank()) {
                Text(
                    text = "• $holdSubLabel",
                    color = IpvioColors.TextMuted,
                    fontSize = 8.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun colourMeta(idx: Int, isAr: Boolean): Triple<String, Color, RemoteKey> = when (idx) {
    0 -> Triple(if (isAr) "الزر الأحمر" else "Red Key", IpvioColors.KeyRed, RemoteKey.RED)
    1 -> Triple(if (isAr) "الزر الأخضر" else "Green Key", IpvioColors.KeyGreen, RemoteKey.GREEN)
    2 -> Triple(if (isAr) "الزر الأصفر" else "Yellow Key", IpvioColors.KeyYellow, RemoteKey.YELLOW)
    else -> Triple(if (isAr) "الزر الأزرق" else "Blue Key", IpvioColors.KeyBlue, RemoteKey.BLUE)
}

@Composable
private fun ColourKeyEditorDialog(
    colourName: String,
    colour: Color,
    tapSlot: ColourKeySlot,
    holdSlot: ColourKeySlot,
    isAr: Boolean,
    onTriggerHold: () -> Unit,
    onAssign: (isHold: Boolean, wireValue: String) -> Unit,
    onDismiss: () -> Unit
) {
    var editingHold by remember { mutableStateOf(false) }
    val activeWire = if (editingHold) holdSlot.value else tapSlot.value

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp),
            shape = RoundedCornerShape(22.dp),
            color = IpvioColors.Surface,
            border = BorderStroke(1.dp, colour.copy(alpha = 0.6f))
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusDot(color = colour, size = 12.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = colourName,
                            color = IpvioColors.TextPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    TextButton(onClick = onTriggerHold) {
                        Text(
                            text = if (isAr) "تنفيذ الضغطة المطوّلة" else "Send Hold Now",
                            color = colour,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !editingHold,
                        onClick = { editingHold = false },
                        label = { Text(if (isAr) "ضغطة قصيرة" else "Short Tap") }
                    )
                    FilterChip(
                        selected = editingHold,
                        onClick = { editingHold = true },
                        label = { Text(if (isAr) "ضغطة مطوّلة" else "Long Hold") }
                    )
                }

                Spacer(Modifier.height(10.dp))
                LazyColumn(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(ColourKeyPresets.ALL, key = { it.wire }) { opt ->
                        val selected = opt.wire == activeWire
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onAssign(editingHold, opt.wire) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) colour.copy(alpha = 0.18f) else IpvioColors.SurfaceRaised,
                            border = BorderStroke(
                                1.dp,
                                if (selected) colour else IpvioColors.Hairline
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (isAr) opt.labelAr else opt.labelEn,
                                    color = IpvioColors.TextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                )
                                if (selected) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = colour)
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = IpvioColors.Accent,
                        contentColor = IpvioColors.FocusInk
                    )
                ) {
                    Text(if (isAr) "تم" else "Done", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun SleepTimerDialog(
    isAr: Boolean,
    currentMinutes: Int,
    remainingVodSeconds: Int = 0,
    onSelect: (Int) -> Unit,
    onSelectEndOfMedia: (Int) -> Unit = {},
    onDismiss: () -> Unit
) {
    val options = listOf(0, 15, 30, 45, 60, 90, 120)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = IpvioColors.Surface,
        title = {
            Text(
                text = if (isAr) "مؤقت إيقاف البث (Sleep Timer)" else "Sleep Timer",
                color = IpvioColors.TextPrimary,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (remainingVodSeconds >= 10) {
                    val remMin = ((remainingVodSeconds + 59) / 60).coerceAtLeast(1)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectEndOfMedia(remainingVodSeconds) },
                        shape = RoundedCornerShape(10.dp),
                        color = IpvioColors.AccentTint,
                        border = BorderStroke(1.dp, IpvioColors.Accent)
                    ) {
                        Text(
                            text = if (isAr)
                                "🎬 عند نهاية الفيلم / الحلقة (~$remMin دقيقة)"
                            else
                                "🎬 End of current movie / episode (~$remMin min)",
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            color = IpvioColors.Accent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                options.forEach { mins ->
                    val active = (mins == 0 && currentMinutes == 0) || (mins > 0 && currentMinutes == mins)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(mins) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) IpvioColors.AccentTint else IpvioColors.SurfaceRaised,
                        border = BorderStroke(1.dp, if (active) IpvioColors.Accent else IpvioColors.Hairline)
                    ) {
                        Text(
                            text = if (mins == 0) {
                                if (isAr) "إيقاف المؤقت" else "Off"
                            } else {
                                if (isAr) "بعد $mins دقيقة" else "After $mins minutes"
                            },
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            color = IpvioColors.TextPrimary,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isAr) "إغلاق" else "Close", color = IpvioColors.TextSecondary)
            }
        }
    )
}

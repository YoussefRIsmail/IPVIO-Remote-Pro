package com.ipvio.remote.pro.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ipvio.remote.pro.data.DiscoveredDevice
import com.ipvio.remote.pro.data.SavedDevice
import com.ipvio.remote.pro.ui.components.QrScannerDialog
import com.ipvio.remote.pro.ui.components.SectionCard
import com.ipvio.remote.pro.ui.components.StatusDot
import com.ipvio.remote.pro.ui.components.ltrIsolate
import com.ipvio.remote.pro.ui.theme.IpvioColors
import com.ipvio.remote.pro.vm.UiState
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ConnectScreen(
    state: UiState,
    onScan: () -> Unit,
    onStopScan: () -> Unit,
    onOpenQr: () -> Unit,
    onCloseQr: () -> Unit,
    onQrScanned: (String) -> Unit,
    onSelectDiscovered: (DiscoveredDevice) -> Unit,
    onConnectSaved: (SavedDevice) -> Unit,
    onRemoveSaved: (SavedDevice) -> Unit,
    onManualConnect: (host: String, port: Int, code: String) -> Unit,
    onDismissPinPrompt: () -> Unit
) {
    val isAr = state.isAr
    var manualHost by remember(state.currentDevice?.host) {
        mutableStateOf(state.currentDevice?.host ?: "")
    }
    var manualPort by remember(state.currentDevice?.port) {
        mutableStateOf((state.currentDevice?.port ?: 8765).toString())
    }
    var manualPin by remember { mutableStateOf("") }

    if (state.showQrScanner) {
        QrScannerDialog(
            isAr = isAr,
            onResult = onQrScanned,
            onDismiss = onCloseQr
        )
    }

    state.pinPromptDevice?.let { target ->
        PinPairingDialog(
            device = target,
            isAr = isAr,
            wrongCode = state.pinPromptWrongCode,
            lockoutSeconds = state.lockoutSeconds,
            isConnecting = state.isConnecting,
            onConfirm = { pin -> onManualConnect(target.host, target.port, pin) },
            onDismiss = onDismissPinPrompt
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Lockout warning if rate-limited (HTTP 429)
        if (state.lockoutSeconds > 0) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = IpvioColors.Danger.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, IpvioColors.Danger)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.LockClock, contentDescription = null, tint = IpvioColors.Danger)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = if (isAr)
                                "تم قفل المحاولات مؤقتاً من التلفزيون — انتظر ${state.lockoutSeconds} ثانية"
                            else
                                "Too many attempts — wait ${state.lockoutSeconds}s before retrying",
                            color = IpvioColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Radar + Auto Discovery + QR Scanner Hero Card
        item {
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadarAnimation(
                        isScanning = state.isScanning,
                        accent = IpvioColors.Accent
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (state.isScanning) {
                                if (isAr) "جاري البحث على الـ Wi-Fi..." else "Scanning Wi-Fi LAN..."
                            } else {
                                if (isAr) "الاتصال بتلفزيون IPVIO" else "Connect to IPVIO TV"
                            },
                            color = IpvioColors.TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = buildString {
                                append(if (isAr) "الشبكة: " else "Subnet: ")
                                append(ltrIsolate(state.subnetLabel.ifBlank { "192.168.1.x" }))
                                append(" • ")
                                append(ltrIsolate("8765–8775"))
                            },
                            color = IpvioColors.TextSecondary,
                            fontSize = 12.sp
                        )
                        if (state.scanWifiBound) {
                            Spacer(Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                StatusDot(color = IpvioColors.Accent, size = 6.dp)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isAr) "مرتبط مباشرة بشريحة Wi-Fi (يتجاهل 4G/5G)" else "Direct Wi-Fi Socket Bound (bypasses cellular)",
                                    color = IpvioColors.AccentSoft,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }

                if (state.isScanning) {
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { state.scanProgress.coerceIn(0.03f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(CircleShape),
                        color = IpvioColors.Accent,
                        trackColor = IpvioColors.SurfaceOverlayStrong
                    )
                }

                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = if (state.isScanning) onStopScan else onScan,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (state.isScanning) IpvioColors.SurfaceRaised else IpvioColors.Accent,
                            contentColor = if (state.isScanning) IpvioColors.TextPrimary else IpvioColors.FocusInk
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = if (state.isScanning) Icons.Rounded.Stop else Icons.Rounded.WifiFind,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (state.isScanning) {
                                if (isAr) "إيقاف" else "Stop"
                            } else {
                                if (isAr) "بحث تلقائي" else "Auto Scan"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedButton(
                        onClick = onOpenQr,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, IpvioColors.Accent)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCodeScanner,
                            contentDescription = null,
                            tint = IpvioColors.Accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isAr) "مسح QR" else "Scan QR",
                            color = IpvioColors.Accent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Discovered TVs
        if (state.discoveredDevices.isNotEmpty()) {
            item {
                Text(
                    text = if (isAr)
                        "الأجهزة المكتشفة الآن (${state.discoveredDevices.size})"
                    else
                        "Discovered TVs (${state.discoveredDevices.size})",
                    color = IpvioColors.AccentSoft,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            items(state.discoveredDevices, key = { "disc_${it.id}" }) { dev ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectDiscovered(dev) },
                    shape = RoundedCornerShape(16.dp),
                    color = IpvioColors.Surface,
                    border = BorderStroke(1.dp, IpvioColors.Accent.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(IpvioColors.AccentTint),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Tv, contentDescription = null, tint = IpvioColors.Accent)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = dev.name,
                                color = IpvioColors.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Text(
                                text = ltrIsolate("${dev.host}:${dev.port} • ${dev.latencyMs} ms") +
                                    if (dev.viaMdns) " • mDNS" else "",
                                color = IpvioColors.TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                        FilledTonalButton(
                            onClick = { onSelectDiscovered(dev) },
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = IpvioColors.AccentTint,
                                contentColor = IpvioColors.Accent
                            )
                        ) {
                            Text(if (isAr) "اتصال" else "Connect", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Saved TVs
        if (state.savedDevices.isNotEmpty()) {
            item {
                Text(
                    text = if (isAr) "الأجهزة المحفوظة" else "Saved TVs",
                    color = IpvioColors.TextSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            items(state.savedDevices, key = { "saved_${it.id}" }) { saved ->
                val isCurrent = state.isConnected && state.currentDevice?.id == saved.id
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onConnectSaved(saved) },
                    shape = RoundedCornerShape(16.dp),
                    color = IpvioColors.Surface,
                    border = BorderStroke(
                        1.dp,
                        if (isCurrent) IpvioColors.Accent else IpvioColors.Hairline
                    )
                ) {
                    var revealPin by remember(saved.id) { mutableStateOf(false) }
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusDot(
                            color = if (isCurrent) IpvioColors.Accent else IpvioColors.TextMuted,
                            size = 10.dp
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = saved.name,
                                color = IpvioColors.TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp
                            )
                            Text(
                                text = ltrIsolate(
                                    "${saved.host}:${saved.port} • PIN ${if (revealPin) saved.code else "••••"}"
                                ),
                                color = IpvioColors.TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                        IconButton(onClick = { revealPin = !revealPin }) {
                            Icon(
                                imageVector = if (revealPin) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (revealPin) "Hide PIN" else "Show PIN",
                                tint = IpvioColors.TextMuted
                            )
                        }
                        if (isCurrent) {
                            Text(
                                text = if (isAr) "متصل" else "Active",
                                color = IpvioColors.Accent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            TextButton(onClick = { onConnectSaved(saved) }) {
                                Text(if (isAr) "اتصال" else "Connect", color = IpvioColors.Accent)
                            }
                        }
                        IconButton(onClick = { onRemoveSaved(saved) }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete",
                                tint = IpvioColors.TextMuted
                            )
                        }
                    }
                }
            }
        }

        // Manual Connection (Forced LTR inputs so IP dots & digits never invert in Arabic)
        item {
            SectionCard {
                Text(
                    text = if (isAr) "اتصال يدوي (IP أو رابط كامل)" else "Manual Connect (IP or Full Link)",
                    color = IpvioColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (isAr)
                        "أدخل عنوان الـ IP الظاهر في التلفزيون وكود الاقتران المكون من 4 أرقام"
                    else
                        "Enter the TV IP address and the 4-digit pairing PIN shown on screen",
                    color = IpvioColors.TextSecondary,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(12.dp))

                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = manualHost,
                            onValueChange = { manualHost = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("IP / http://192.168.1.5:8765/r?code=...") },
                            placeholder = { Text("192.168.1.5") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = manualPort,
                                onValueChange = { manualPort = it.filter { c -> c.isDigit() }.take(5) },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                label = { Text("Port") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                            OutlinedTextField(
                                value = manualPin,
                                onValueChange = { manualPin = it.filter { c -> c.isDigit() || c in '٠'..'٩' }.take(4) },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                label = { Text("PIN (4 digits)") },
                                placeholder = { Text("1234") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = {
                        val p = manualPort.toIntOrNull() ?: 8765
                        onManualConnect(manualHost, p, manualPin)
                    },
                    enabled = !state.isConnecting && state.lockoutSeconds == 0,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = IpvioColors.Accent,
                        contentColor = IpvioColors.FocusInk
                    )
                ) {
                    if (state.isConnecting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = IpvioColors.FocusInk
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = if (isAr) "اقتران واتصال الآن" else "Pair & Connect Now",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun PinPairingDialog(
    device: DiscoveredDevice,
    isAr: Boolean,
    wrongCode: Boolean,
    lockoutSeconds: Int,
    isConnecting: Boolean,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var pin by remember(device.id) { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = IpvioColors.Surface,
        titleContentColor = IpvioColors.TextPrimary,
        textContentColor = IpvioColors.TextSecondary,
        title = {
            Text(
                text = if (isAr) "إدخال كود الاقتران" else "Enter Pairing PIN",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column {
                Text(
                    text = if (isAr)
                        "أدخل الكود الرباعي الظاهر على شاشة التلفزيون (${ltrIsolate("${device.host}:${device.port}")})"
                    else
                        "Enter the 4-digit PIN displayed on ${device.host}:${device.port}"
                )
                if (wrongCode) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (isAr) "الكود غير صحيح أو تغيّر، تأكد من الشاشة" else "Incorrect or rotated PIN, please check TV",
                        color = IpvioColors.Danger,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(Modifier.height(12.dp))
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    OutlinedTextField(
                        value = pin,
                        onValueChange = {
                            pin = it.filter { ch -> ch.isDigit() || ch in '٠'..'٩' }.take(4)
                            if (pin.length == 4 && !isConnecting && lockoutSeconds == 0) {
                                onConfirm(pin)
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("4-Digit PIN") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(pin) },
                enabled = pin.length == 4 && !isConnecting && lockoutSeconds == 0,
                colors = ButtonDefaults.buttonColors(
                    containerColor = IpvioColors.Accent,
                    contentColor = IpvioColors.FocusInk
                )
            ) {
                Text(if (isAr) "اتصال" else "Connect", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isAr) "إلغاء" else "Cancel", color = IpvioColors.TextSecondary)
            }
        }
    )
}

@Composable
fun RadarAnimation(
    isScanning: Boolean,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "radar")
    val angleDeg by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sweep"
    )

    Box(
        modifier = modifier.size(56.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(color = accent.copy(alpha = 0.14f), radius = r, center = center)
            drawCircle(color = accent.copy(alpha = 0.28f), radius = r, center = center, style = Stroke(1.2.dp.toPx()))
            drawCircle(color = accent.copy(alpha = 0.20f), radius = r * 0.62f, center = center, style = Stroke(1.dp.toPx()))
            if (isScanning) {
                val rad = Math.toRadians(angleDeg.toDouble())
                val end = Offset(
                    x = center.x + (r * cos(rad)).toFloat(),
                    y = center.y + (r * sin(rad)).toFloat()
                )
                drawLine(
                    brush = Brush.linearGradient(listOf(accent.copy(alpha = 0.15f), accent)),
                    start = center,
                    end = end,
                    strokeWidth = 2.4.dp.toPx()
                )
            }
            drawCircle(color = accent, radius = 4.dp.toPx(), center = center)
        }
    }
}

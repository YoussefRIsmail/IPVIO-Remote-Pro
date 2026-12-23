package com.ipvio.remote.pro.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ipvio.remote.pro.data.AppLanguage
import com.ipvio.remote.pro.data.ManagedCategory
import com.ipvio.remote.pro.data.PlaylistItem
import com.ipvio.remote.pro.ui.components.SectionCard
import com.ipvio.remote.pro.ui.components.StatusDot
import com.ipvio.remote.pro.ui.components.ltrIsolate
import com.ipvio.remote.pro.ui.theme.AppThemeId
import com.ipvio.remote.pro.ui.theme.IpvioColors
import com.ipvio.remote.pro.vm.UiState

@Composable
fun SetupScreen(
    state: UiState,
    onSelectTheme: (AppThemeId) -> Unit,
    onSelectAppLanguage: (AppLanguage) -> Unit,
    onToggleAutoConnect: () -> Unit,
    onToggleHaptics: () -> Unit,
    onToggleKeepScreenOn: () -> Unit,
    onToggleHardwareVolume: () -> Unit,
    onToggleTouchpad: () -> Unit,
    onSelectTvLanguage: (String) -> Unit,
    onSwitchPlaylist: (Int) -> Unit,
    onPinPrimaryPlaylist: (PlaylistItem) -> Unit,
    onReturnToPrimary: () -> Unit,
    onRenamePlaylist: (Int, String) -> Unit,
    onUpdateXtreamCreds: (Int, String, String, String) -> Unit,
    onDeletePlaylist: (Int) -> Unit,
    onRefreshPlaylists: () -> Unit,
    onSendM3u: (url: String, name: String) -> Unit,
    onSendXtream: (host: String, user: String, pass: String, name: String) -> Unit,
    onSendStalker: (portal: String, mac: String, name: String) -> Unit,
    onLoadManagedCats: (String) -> Unit,
    onToggleCatHidden: (ManagedCategory) -> Unit,
    onToggleCatFav: (ManagedCategory) -> Unit,
    onMoveCat: (ManagedCategory, String) -> Unit,
    onSetAdultHidden: (hide: Boolean, pin: String) -> Unit,
    onDisconnect: () -> Unit
) {
    val isAr = state.isAr
    var renamingPl by remember { mutableStateOf<PlaylistItem?>(null) }
    var editingXtreamPl by remember { mutableStateOf<PlaylistItem?>(null) }
    var deletingPl by remember { mutableStateOf<PlaylistItem?>(null) }
    var adultPinTargetHide by remember { mutableStateOf<Boolean?>(null) }

    // Add playlist inputs
    var addType by remember { mutableIntStateOf(0) } // 0 = M3U, 1 = Xtream, 2 = Stalker
    var plName by remember { mutableStateOf("") }
    var m3uUrl by remember { mutableStateOf("") }
    var xtHost by remember { mutableStateOf("") }
    var xtUser by remember { mutableStateOf("") }
    var xtPass by remember { mutableStateOf("") }
    var stPortal by remember { mutableStateOf("") }
    var stMac by remember { mutableStateOf("") }

    renamingPl?.let { pl ->
        var txt by remember(pl) { mutableStateOf(pl.name) }
        AlertDialog(
            onDismissRequest = { renamingPl = null },
            containerColor = IpvioColors.Surface,
            title = { Text(if (isAr) "إعادة تسمية القائمة" else "Rename Playlist", color = IpvioColors.TextPrimary) },
            text = {
                OutlinedTextField(
                    value = txt,
                    onValueChange = { txt = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRenamePlaylist(pl.index, txt)
                        renamingPl = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = IpvioColors.Accent, contentColor = IpvioColors.FocusInk)
                ) {
                    Text(if (isAr) "حفظ" else "Save", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingPl = null }) {
                    Text(if (isAr) "إلغاء" else "Cancel", color = IpvioColors.TextSecondary)
                }
            }
        )
    }

    editingXtreamPl?.let { pl ->
        var s by remember(pl) { mutableStateOf(pl.server.ifBlank { pl.host }) }
        var u by remember(pl) { mutableStateOf(pl.user) }
        var p by remember(pl) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { editingXtreamPl = null },
            containerColor = IpvioColors.Surface,
            title = { Text(if (isAr) "تحديث بيانات Xtream" else "Edit Xtream Credentials", color = IpvioColors.TextPrimary) },
            text = {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = s, onValueChange = { s = it }, singleLine = true, label = { Text("Server URL") })
                        OutlinedTextField(value = u, onValueChange = { u = it }, singleLine = true, label = { Text("Username") })
                        OutlinedTextField(
                            value = p,
                            onValueChange = { p = it },
                            singleLine = true,
                            label = { Text("Password") },
                            visualTransformation = PasswordVisualTransformation()
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateXtreamCreds(pl.index, s, u, p)
                        editingXtreamPl = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = IpvioColors.Accent, contentColor = IpvioColors.FocusInk)
                ) {
                    Text(if (isAr) "تحديث" else "Update", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingXtreamPl = null }) {
                    Text(if (isAr) "إلغاء" else "Cancel", color = IpvioColors.TextSecondary)
                }
            }
        )
    }

    deletingPl?.let { pl ->
        AlertDialog(
            onDismissRequest = { deletingPl = null },
            containerColor = IpvioColors.Surface,
            title = { Text(if (isAr) "حذف القائمة؟" else "Delete Playlist?", color = IpvioColors.TextPrimary) },
            text = { Text(pl.name, color = IpvioColors.TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePlaylist(pl.index)
                        deletingPl = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = IpvioColors.Danger)
                ) {
                    Text(if (isAr) "حذف" else "Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingPl = null }) {
                    Text(if (isAr) "إلغاء" else "Cancel", color = IpvioColors.TextSecondary)
                }
            }
        )
    }

    adultPinTargetHide?.let { targetHide ->
        var pin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { adultPinTargetHide = null },
            containerColor = IpvioColors.Surface,
            title = { Text(if (isAr) "رمز الرقابة الأبوية" else "Parental PIN", color = IpvioColors.TextPrimary) },
            text = {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { pin = it.take(8) },
                        singleLine = true,
                        label = { Text("PIN") },
                        visualTransformation = PasswordVisualTransformation()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSetAdultHidden(targetHide, pin)
                        adultPinTargetHide = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = IpvioColors.Accent, contentColor = IpvioColors.FocusInk)
                ) {
                    Text(if (isAr) "تأكيد" else "Confirm", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { adultPinTargetHide = null }) {
                    Text(if (isAr) "إلغاء" else "Cancel", color = IpvioColors.TextSecondary)
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Five Dark Cinema & OLED Themes
        item {
            SectionCard {
                Text(
                    text = if (isAr) "الثيمات السينمائية (Dark Cinema & OLED)" else "Dark Cinema & OLED Themes",
                    color = IpvioColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppThemeId.entries.forEach { t ->
                        val selected = state.themeId == t
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectTheme(t) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) IpvioColors.AccentTint else IpvioColors.SurfaceRaised,
                            border = BorderStroke(1.dp, if (selected) IpvioColors.Accent else IpvioColors.Hairline)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(t.swatch)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = if (isAr) t.titleAr else t.titleEn,
                                        color = IpvioColors.TextPrimary,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                                if (selected) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = IpvioColors.Accent)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. App Language & Pro Remote Behavior
        item {
            SectionCard {
                Text(
                    text = if (isAr) "لغة التطبيق وتجربة التحكم Pro" else "App Language & Pro Controls",
                    color = IpvioColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = state.appLanguage == lang,
                            onClick = { onSelectAppLanguage(lang) },
                            label = { Text(if (isAr) lang.labelAr else lang.labelEn) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                SettingSwitchRow(
                    title = if (isAr) "اتصال تلقائي عند الفتح" else "Auto-connect on launch",
                    subtitle = if (isAr) "الاتصال بآخر تلفزيون محفوظ تلقائياً" else "Reconnect to last paired TV automatically",
                    checked = state.autoConnect,
                    onToggle = onToggleAutoConnect
                )
                SettingSwitchRow(
                    title = if (isAr) "اهتزاز لمسي للأزرار (Haptics)" else "Tactile Haptic Feedback",
                    subtitle = if (isAr) "نبضة خفيفة عند ضغط أزرار الريموت" else "Crisp vibration on remote button presses",
                    checked = state.hapticsEnabled,
                    onToggle = onToggleHaptics
                )
                SettingSwitchRow(
                    title = if (isAr) "إبقاء الشاشة مضاءة" else "Keep Screen Awake",
                    subtitle = if (isAr) "منع انطفاء شاشة الهاتف أثناء الاستخدام" else "Prevent phone screen from sleeping",
                    checked = state.keepScreenOn,
                    onToggle = onToggleKeepScreenOn
                )
                SettingSwitchRow(
                    title = if (isAr) "التحكم بصوت التلفزيون من أزرار الهاتف" else "Hardware Volume Buttons Control TV",
                    subtitle = if (isAr) "رفع وخفض صوت IPVIO بأزرار الصوت الجانبية" else "Use phone physical volume keys for TV volume",
                    checked = state.hardwareVolumeControl,
                    onToggle = onToggleHardwareVolume
                )
                SettingSwitchRow(
                    title = if (isAr) "وضع لوحة اللمس (Touchpad)" else "Swipe Touchpad Mode",
                    subtitle = if (isAr) "السحب للتنقل واللمس لـ OK بدلاً من D-Pad" else "Use swipe gestures instead of circular D-Pad",
                    checked = state.touchpadMode,
                    onToggle = onToggleTouchpad
                )
            }
        }

        // TV-connected sections
        if (state.isConnected) {
            // 3. TV Interface Language (/api/langs)
            if (state.tvLangs.available.isNotEmpty()) {
                item {
                    SectionCard {
                        Text(
                            text = if (isAr) "لغة شاشة التلفزيون (IPVIO TV)" else "TV Display Language",
                            color = IpvioColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            state.tvLangs.available.forEach { tl ->
                                FilterChip(
                                    selected = state.tvLangs.current == tl.code,
                                    onClick = { onSelectTvLanguage(tl.code) },
                                    label = { Text(tl.name.ifBlank { tl.code }) }
                                )
                            }
                        }
                    }
                }
            }

            // 4. Full Playlists Manager + Primary Pin + Add M3U / Xtream / Stalker
            item {
                SectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isAr) "إدارة القوائم والاشتراكات (Playlists)" else "TV Playlists & Subscriptions",
                            color = IpvioColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = onRefreshPlaylists) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = IpvioColors.Accent)
                        }
                    }

                    val activePl = state.activePlaylist
                    val hasPrimary = state.primaryPlaylistIndex >= 0 || state.primaryPlaylistHost.isNotBlank()
                    val onPrimary = activePl != null && (
                        activePl.index == state.primaryPlaylistIndex ||
                            (state.primaryPlaylistHost.isNotBlank() && activePl.host == state.primaryPlaylistHost)
                        )

                    if (hasPrimary && !onPrimary) {
                        Spacer(Modifier.height(6.dp))
                        Button(
                            onClick = onReturnToPrimary,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = IpvioColors.AccentTint,
                                contentColor = IpvioColors.Accent
                            )
                        ) {
                            Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isAr) "الرجوع فوراً للقائمة الأساسية" else "Return to Primary Playlist",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.playlists.forEach { pl ->
                            val isPrimary = pl.index == state.primaryPlaylistIndex ||
                                (state.primaryPlaylistHost.isNotBlank() && pl.host == state.primaryPlaylistHost)
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (pl.active) IpvioColors.AccentTint else IpvioColors.SurfaceRaised,
                                border = BorderStroke(1.dp, if (pl.active) IpvioColors.Accent else IpvioColors.Hairline)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        StatusDot(
                                            color = if (pl.active) IpvioColors.Accent else IpvioColors.TextMuted,
                                            size = 9.dp
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = (if (isPrimary) "★ " else "") + pl.name,
                                                color = IpvioColors.TextPrimary,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val sub = buildList {
                                                if (pl.isXtream) add("Xtream") else add("M3U")
                                                if (pl.host.isNotBlank()) add(ltrIsolate(pl.host))
                                                if (pl.user.isNotBlank()) add(ltrIsolate(pl.user))
                                            }.joinToString(" • ")
                                            Text(sub, color = IpvioColors.TextMuted, fontSize = 11.sp, maxLines = 1)
                                        }
                                        if (!pl.active) {
                                            FilledTonalButton(
                                                onClick = { onSwitchPlaylist(pl.index) },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                            ) {
                                                Text(if (isAr) "تفعيل" else "Use", fontSize = 12.sp)
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        TextButton(onClick = { onPinPrimaryPlaylist(pl) }) {
                                            Icon(
                                                imageVector = if (isPrimary) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                                contentDescription = null,
                                                tint = IpvioColors.KeyYellow,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = if (isAr) "أساسية" else "Primary",
                                                color = IpvioColors.KeyYellow,
                                                fontSize = 11.sp
                                            )
                                        }
                                        TextButton(onClick = { renamingPl = pl }) {
                                            Text(if (isAr) "تسمية" else "Rename", fontSize = 11.sp)
                                        }
                                        if (pl.isXtream) {
                                            TextButton(onClick = { editingXtreamPl = pl }) {
                                                Text("Xtream", fontSize = 11.sp, color = IpvioColors.AccentSoft)
                                            }
                                        }
                                        IconButton(onClick = { deletingPl = pl }, modifier = Modifier.size(32.dp)) {
                                            Icon(
                                                Icons.Rounded.DeleteOutline,
                                                contentDescription = "Delete",
                                                tint = IpvioColors.Danger,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider(color = IpvioColors.Hairline)
                    Spacer(Modifier.height(12.dp))

                    Text(
                        text = if (isAr) "إضافة قائمة جديدة للتلفزيون" else "Send New Playlist to TV",
                        color = IpvioColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = addType == 0, onClick = { addType = 0 }, label = { Text("M3U URL") })
                        FilterChip(selected = addType == 1, onClick = { addType = 1 }, label = { Text("Xtream") })
                        FilterChip(selected = addType == 2, onClick = { addType = 2 }, label = { Text("Stalker") })
                    }
                    Spacer(Modifier.height(8.dp))

                    OutlinedTextField(
                        value = plName,
                        onValueChange = { plName = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text(if (isAr) "اسم القائمة (اختياري)" else "Playlist Name (optional)") }
                    )
                    Spacer(Modifier.height(8.dp))

                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            when (addType) {
                                0 -> {
                                    OutlinedTextField(
                                        value = m3uUrl,
                                        onValueChange = { m3uUrl = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true,
                                        label = { Text("http://.../playlist.m3u") }
                                    )
                                }
                                1 -> {
                                    OutlinedTextField(
                                        value = xtHost,
                                        onValueChange = { xtHost = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true,
                                        label = { Text("Server (http://host:port)") }
                                    )
                                    OutlinedTextField(
                                        value = xtUser,
                                        onValueChange = { xtUser = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true,
                                        label = { Text("Username") }
                                    )
                                    OutlinedTextField(
                                        value = xtPass,
                                        onValueChange = { xtPass = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true,
                                        label = { Text("Password") },
                                        visualTransformation = PasswordVisualTransformation()
                                    )
                                }
                                else -> {
                                    OutlinedTextField(
                                        value = stPortal,
                                        onValueChange = { stPortal = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true,
                                        label = { Text("Portal URL (http://.../c/)") }
                                    )
                                    OutlinedTextField(
                                        value = stMac,
                                        onValueChange = { stMac = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true,
                                        label = { Text("MAC (00:1A:79:...)") }
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            when (addType) {
                                0 -> {
                                    onSendM3u(m3uUrl, plName)
                                    m3uUrl = ""
                                }
                                1 -> {
                                    onSendXtream(xtHost, xtUser, xtPass, plName)
                                    xtPass = ""
                                }
                                else -> {
                                    onSendStalker(stPortal, stMac, plName)
                                }
                            }
                            plName = ""
                        },
                        enabled = !state.isSendingPlaylist,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = IpvioColors.Accent,
                            contentColor = IpvioColors.FocusInk
                        )
                    ) {
                        Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isAr) "إرسال للتلفزيون" else "Send to TV", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // 5. Parental / +18 Filter (/api/adult)
            item {
                SectionCard {
                    Text(
                        text = if (isAr) "الرقابة العائلية (+18 Adult Filter)" else "Parental / +18 Filter",
                        color = IpvioColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    SettingSwitchRow(
                        title = if (isAr) "إخفاء تصنيفات البالغين (+18)" else "Hide Adult (+18) Content",
                        subtitle = if (state.adultState.pinSet) {
                            if (isAr) "محمي برمز PIN على التلفزيون" else "Protected by TV PIN"
                        } else {
                            if (isAr) "تصفية القنوات والأفلام غير العائلية" else "Filter adult categories on TV"
                        },
                        checked = state.adultState.hidden,
                        onToggle = {
                            val nextHide = !state.adultState.hidden
                            if (state.adultState.pinSet) adultPinTargetHide = nextHide
                            else onSetAdultHidden(nextHide, "")
                        }
                    )
                }
            }

            // 6. Categories Manager (/api/vcats)
            item {
                SectionCard {
                    Text(
                        text = if (isAr) "ترتيب وإخفاء التصنيفات على التلفزيون" else "Manage TV Categories",
                        color = IpvioColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "live" to (if (isAr) "مباشر" else "Live"),
                            "movies" to (if (isAr) "أفلام" else "Movies"),
                            "series" to (if (isAr) "مسلسلات" else "Series")
                        ).forEach { (area, label) ->
                            FilterChip(
                                selected = state.managedArea == area,
                                onClick = { onLoadManagedCats(area) },
                                label = { Text(label) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    if (state.isLoadingManagedCats) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), color = IpvioColors.Accent)
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.managedCategories.take(30).forEach { cat ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = IpvioColors.SurfaceRaised,
                                    border = BorderStroke(1.dp, IpvioColors.Hairline)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = cat.displayName,
                                            color = if (cat.hidden) IpvioColors.TextMuted else IpvioColors.TextPrimary,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(onClick = { onToggleCatFav(cat) }, modifier = Modifier.size(30.dp)) {
                                            Icon(
                                                imageVector = if (cat.fav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                                contentDescription = "Fav",
                                                tint = if (cat.fav) IpvioColors.KeyYellow else IpvioColors.TextMuted,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                        IconButton(onClick = { onToggleCatHidden(cat) }, modifier = Modifier.size(30.dp)) {
                                            Icon(
                                                imageVector = if (cat.hidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                contentDescription = "Hide",
                                                tint = if (cat.hidden) IpvioColors.Danger else IpvioColors.Accent,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                        IconButton(onClick = { onMoveCat(cat, "up") }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Up", tint = IpvioColors.TextSecondary)
                                        }
                                        IconButton(onClick = { onMoveCat(cat, "down") }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Down", tint = IpvioColors.TextSecondary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 7. Disconnect
            item {
                OutlinedButton(
                    onClick = onDisconnect,
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, IpvioColors.Danger),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.LinkOff, contentDescription = null, tint = IpvioColors.Danger)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isAr) "قطع الاتصال بالتلفزيون الحالي" else "Disconnect from Current TV",
                        color = IpvioColors.Danger,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle() }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = IpvioColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(text = subtitle, color = IpvioColors.TextSecondary, fontSize = 12.sp)
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = IpvioColors.FocusInk,
                checkedTrackColor = IpvioColors.Accent
            )
        )
    }
}

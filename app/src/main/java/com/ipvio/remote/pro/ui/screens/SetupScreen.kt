package com.ipvio.remote.pro.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ipvio.remote.pro.BuildConfig
import com.ipvio.remote.pro.data.AppLanguage
import com.ipvio.remote.pro.data.ManagedCategory
import com.ipvio.remote.pro.data.PlaylistItem
import com.ipvio.remote.pro.notifications.IpvioNotificationHelper
import com.ipvio.remote.pro.ui.components.SectionCard
import com.ipvio.remote.pro.ui.components.StatusDot
import com.ipvio.remote.pro.ui.components.ltrIsolate
import com.ipvio.remote.pro.ui.theme.AppThemeId
import com.ipvio.remote.pro.ui.theme.IpvioColors
import com.ipvio.remote.pro.vm.UiState
import kotlinx.coroutines.launch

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
    onToggleQuickRemoteNotif: () -> Unit,
    onToggleSmartAlertsNotif: () -> Unit,
    onSendTestNotif: () -> Unit,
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
    onDisconnect: () -> Unit,
    onClearPendingSharedM3u: () -> Unit = {},
    onBuildBackupJson: (suspend (includePins: Boolean) -> String)? = null,
    onRestoreBackupJson: ((String) -> Unit)? = null
) {
    val isAr = state.isAr
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var renamingPl by remember { mutableStateOf<PlaylistItem?>(null) }
    var editingXtreamPl by remember { mutableStateOf<PlaylistItem?>(null) }
    var deletingPl by remember { mutableStateOf<PlaylistItem?>(null) }
    var adultPinTargetHide by remember { mutableStateOf<Boolean?>(null) }
    var showFullCategoriesModal by remember { mutableStateOf(false) }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onSendTestNotif()
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null && onBuildBackupJson != null) {
            scope.launch {
                runCatching {
                    val json = onBuildBackupJson(false)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                    android.widget.Toast.makeText(
                        context,
                        if (isAr) "تم تصدير النسخة الاحتياطية بنجاح" else "Backup exported successfully",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && onRestoreBackupJson != null) {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (!text.isNullOrBlank()) {
                    onRestoreBackupJson(text)
                }
            }
        }
    }

    // Add playlist inputs
    var addType by remember { mutableIntStateOf(0) } // 0 = M3U, 1 = Xtream, 2 = Stalker
    var plName by remember { mutableStateOf("") }
    var m3uUrl by remember { mutableStateOf("") }
    var xtHost by remember { mutableStateOf("") }
    var xtUser by remember { mutableStateOf("") }
    var xtPass by remember { mutableStateOf("") }
    var stPortal by remember { mutableStateOf("") }
    var stMac by remember { mutableStateOf("") }

    LaunchedEffect(state.pendingSharedM3uUrl) {
        val shared = state.pendingSharedM3uUrl
        if (!shared.isNullOrBlank()) {
            addType = 0
            m3uUrl = shared
            onClearPendingSharedM3u()
        }
    }

    if (showFullCategoriesModal) {
        FullCategoriesManagerDialog(
            state = state,
            onSelectArea = onLoadManagedCats,
            onToggleHidden = onToggleCatHidden,
            onToggleFav = onToggleCatFav,
            onMove = onMoveCat,
            onDismiss = { showFullCategoriesModal = false }
        )
    }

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
        // 1. Smart Notifications & Lock-Screen Quick Remote Card
        item {
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = IpvioColors.Accent
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isAr) "الإشعارات الذكية والريموت السريع" else "Smart Notifications & Lock-Screen Remote",
                        color = IpvioColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(8.dp))
                SettingSwitchRow(
                    title = if (isAr) "ريموت سريع في شاشة القفل وستارة الإشعارات" else "Lock-Screen & Shade Quick Remote",
                    subtitle = if (isAr)
                        "يعرض اسم القناة/الفيلم الحالي مع أزرار (-10ث / إيقاف مؤقت / +30ث / كتم / قناة+) بدون فتح التطبيق"
                    else
                        "Control Play/Pause, -10s/+30s, Mute, and CH+ right from your notification shade",
                    checked = state.quickRemoteNotif,
                    onToggle = onToggleQuickRemoteNotif
                )
                SettingSwitchRow(
                    title = if (isAr) "تنبيهات المباريات المثبّتة ومؤقت النوم" else "Pinned Match Kickoff & Sleep Timer Alerts",
                    subtitle = if (isAr)
                        "إشعار فوري عند بدء مباراة مثبّتة بزر مشاهدة مباشر، وعدّاد لمؤقت إيقاف التلفزيون"
                    else
                        "Alert when pinned/favorite matches go LIVE + interactive sleep timer countdown",
                    checked = state.smartAlertsNotif,
                    onToggle = onToggleSmartAlertsNotif
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            !IpvioNotificationHelper.canPost(context)
                        ) {
                            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            onSendTestNotif()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, IpvioColors.Accent),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Notifications, contentDescription = null, tint = IpvioColors.Accent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isAr) "تفعيل وتجربة الإشعارات الآن" else "Enable & Test Notification Now",
                        color = IpvioColors.Accent,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // 2. Five Dark Cinema & OLED Themes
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

        // 3. App Language & Pro Remote Behavior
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
            // 4. Categories Manager ("live" | "movie" | "series" — zero jump, full modal + quick preview)
            item {
                SectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isAr) "ترتيب وإخفاء التصنيفات على التلفزيون" else "Manage TV Categories",
                                color = IpvioColors.TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            val totalCount = state.managedCategories.size
                            val hiddenCount = state.managedCategories.count { it.hidden }
                            if (totalCount > 0) {
                                Text(
                                    text = if (isAr)
                                        "الإجمالي: $totalCount تصنيف • المخفي: $hiddenCount"
                                    else
                                        "Total: $totalCount • Hidden: $hiddenCount",
                                    color = IpvioColors.AccentSoft,
                                    fontSize = 12.sp
                                )
                            }
                        }
                        IconButton(onClick = { onLoadManagedCats(state.managedArea) }) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = IpvioColors.Accent)
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    // Exact IPVIO TV server area codes: "live", "movie" (singular!), "series"
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "live" to (if (isAr) "مباشر" else "Live"),
                            "movie" to (if (isAr) "أفلام" else "Movies"),
                            "series" to (if (isAr) "مسلسلات" else "Series")
                        ).forEach { (area, label) ->
                            FilterChip(
                                selected = state.managedArea == area,
                                onClick = { onLoadManagedCats(area) },
                                label = { Text(label, fontWeight = if (state.managedArea == area) FontWeight.Bold else FontWeight.Normal) }
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Button(
                        onClick = {
                            if (state.managedCategories.isEmpty()) onLoadManagedCats(state.managedArea)
                            showFullCategoriesModal = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = IpvioColors.Accent,
                            contentColor = IpvioColors.FocusInk
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isAr)
                                "فتح مدير التصنيفات الكامل مع البحث (${state.managedCategories.size})"
                            else
                                "Open Full Categories Manager (${state.managedCategories.size})",
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    if (state.isLoadingManagedCats && state.managedCategories.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(26.dp), color = IpvioColors.Accent)
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.managedCategories.take(8).forEach { cat ->
                                ManagedCategoryRow(
                                    cat = cat,
                                    area = state.managedArea,
                                    isAr = isAr,
                                    onToggleFav = { onToggleCatFav(cat) },
                                    onToggleHidden = { onToggleCatHidden(cat) },
                                    onMoveUp = { onMoveCat(cat, "up") },
                                    onMoveDown = { onMoveCat(cat, "down") }
                                )
                            }
                            if (state.managedCategories.size > 8) {
                                TextButton(
                                    onClick = { showFullCategoriesModal = true },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = if (isAr)
                                            "عرض وإدارة كل الـ ${state.managedCategories.size} تصنيف..."
                                        else
                                            "View & manage all ${state.managedCategories.size} categories...",
                                        color = IpvioColors.Accent,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 5. TV Interface Language (/api/langs)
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

            // 6. Full Playlists Manager + Primary Pin + Add M3U / Xtream / Stalker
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
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isAr) "إرسال للتلفزيون" else "Send to TV", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // 7. Parental / +18 Filter (/api/adult)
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

            // 8. Settings Backup & Restore (SAF JSON — zero storage permissions)
            if (onBuildBackupJson != null && onRestoreBackupJson != null) {
                item {
                    SectionCard {
                        Text(
                            text = if (isAr) "النسخ الاحتياطي والاستعادة (JSON)" else "Settings Backup & Restore (JSON)",
                            color = IpvioColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (isAr)
                                "تصدير أو استيراد إعدادات التطبيق والأجهزة المحفوظة (بدون رموز PIN افتراضياً)"
                            else
                                "Export or import app preferences & saved TVs (PINs excluded by default)",
                            color = IpvioColors.TextSecondary,
                            fontSize = 12.sp
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { exportBackupLauncher.launch("ipvio-remote-pro-backup.json") },
                                modifier = Modifier.weight(1f),
                                border = BorderStroke(1.dp, IpvioColors.Accent)
                            ) {
                                Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(16.dp), tint = IpvioColors.Accent)
                                Spacer(Modifier.width(6.dp))
                                Text(if (isAr) "تصدير" else "Export", color = IpvioColors.Accent)
                            }
                            OutlinedButton(
                                onClick = { importBackupLauncher.launch(arrayOf("application/json", "text/plain")) },
                                modifier = Modifier.weight(1f),
                                border = BorderStroke(1.dp, IpvioColors.Hairline)
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp), tint = IpvioColors.TextPrimary)
                                Spacer(Modifier.width(6.dp))
                                Text(if (isAr) "استيراد" else "Import", color = IpvioColors.TextPrimary)
                            }
                        }
                    }
                }
            }

            // 9. About, Local Companion Disclaimer, Developer & Voluntary Support
            item {
                val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
                val devPhone = "01019584594"
                val devEmail = "yousefzaky25@outlook.com"
                SectionCard {
                    Text(
                        text = if (isAr) "عن التطبيق والمطور" else "About & Developer",
                        color = IpvioColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = ltrIsolate("IPVIO Remote Pro v${BuildConfig.VERSION_NAME} (com.ipvio.remote.pro)"),
                        color = IpvioColors.Accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (isAr)
                            "إخلاء مسؤولية: هذا التطبيق ريموت تحكم محلي عبر الـ Wi-Fi فقط، ولا يستضيف أو يوفّر أو يبيع أي قنوات أو أفلام أو قوائم تشغيل."
                        else
                            "Disclaimer: IPVIO Remote Pro is a local Wi-Fi remote control companion app only. It does not host, provide, or sell any media content, channels, or playlists.",
                        color = IpvioColors.TextSecondary,
                        fontSize = 12.sp
                    )
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = IpvioColors.Hairline)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (isAr) "المطور: En. Youssef Reda" else "Developer: En. Youssef Reda",
                        color = IpvioColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = ltrIsolate("© 2026 En. Youssef Reda — All Rights Reserved"),
                        color = IpvioColors.TextMuted,
                        fontSize = 11.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        android.content.Intent(
                                            android.content.Intent.ACTION_VIEW,
                                            android.net.Uri.parse("https://wa.me/201019584594")
                                        )
                                    )
                                }
                            },
                            modifier = Modifier.weight(1f),
                            border = BorderStroke(1.dp, IpvioColors.Hairline)
                        ) {
                            Text(if (isAr) "واتساب" else "WhatsApp", fontSize = 12.sp, color = IpvioColors.TextPrimary)
                        }
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        android.content.Intent(
                                            android.content.Intent.ACTION_DIAL,
                                            android.net.Uri.parse("tel:+201019584594")
                                        )
                                    )
                                }
                            },
                            modifier = Modifier.weight(1f),
                            border = BorderStroke(1.dp, IpvioColors.Hairline)
                        ) {
                            Text(if (isAr) "اتصال" else "Call", fontSize = 12.sp, color = IpvioColors.TextPrimary)
                        }
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        android.content.Intent(
                                            android.content.Intent.ACTION_SENDTO,
                                            android.net.Uri.parse("mailto:$devEmail")
                                        )
                                    )
                                }
                            },
                            modifier = Modifier.weight(1f),
                            border = BorderStroke(1.dp, IpvioColors.Hairline)
                        ) {
                            Text(if (isAr) "بريد" else "Email", fontSize = 12.sp, color = IpvioColors.TextPrimary)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = IpvioColors.SurfaceRaised,
                        border = BorderStroke(1.dp, IpvioColors.Hairline)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Donate For Support Me 🙏",
                                    color = IpvioColors.TextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (isAr)
                                        "دعم تطوعي 100% فقط (لا يفتح مزايا مدفوعة) • فودافون كاش: ${ltrIsolate(devPhone)}"
                                    else
                                        "100% voluntary tip only (unlocks no paid features) • Vodafone Cash: ${ltrIsolate(devPhone)}",
                                    color = IpvioColors.TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            TextButton(
                                onClick = {
                                    clipboard.setText(androidx.compose.ui.text.AnnotatedString(devPhone))
                                    android.widget.Toast.makeText(
                                        context,
                                        if (isAr) "تم نسخ رقم فودافون كاش" else "Vodafone Cash number copied",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                }
                            ) {
                                Text(if (isAr) "نسخ" else "Copy", color = IpvioColors.Accent, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // 10. Disconnect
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
private fun ManagedCategoryRow(
    cat: ManagedCategory,
    area: String,
    isAr: Boolean,
    onToggleFav: () -> Unit,
    onToggleHidden: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (cat.hidden) IpvioColors.Surface else IpvioColors.SurfaceRaised,
        border = BorderStroke(
            1.dp,
            if (cat.hidden) IpvioColors.Danger.copy(alpha = 0.35f) else IpvioColors.Hairline
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = cat.displayName,
                    color = if (cat.hidden) IpvioColors.TextMuted else IpvioColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = if (cat.fav) FontWeight.Bold else FontWeight.Medium,
                    textDecoration = if (cat.hidden) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val badges = buildList {
                    if (cat.isGenre) add(if (isAr) "تصنيف تلقائي" else "Auto Genre")
                    if (cat.count > 0) add("${cat.count}")
                    if (cat.hidden) add(if (isAr) "مخفي على التلفزيون" else "Hidden on TV")
                }.joinToString(" • ")
                if (badges.isNotEmpty()) {
                    Text(
                        text = badges,
                        color = if (cat.hidden) IpvioColors.Danger else IpvioColors.TextMuted,
                        fontSize = 10.sp
                    )
                }
            }

            // Favorite star only applies to Live non-genre groups on IPVIO TV server
            if (!cat.isGenre && area == "live") {
                IconButton(onClick = onToggleFav, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = if (cat.fav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = "Fav",
                        tint = if (cat.fav) IpvioColors.KeyYellow else IpvioColors.TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            IconButton(onClick = onToggleHidden, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = if (cat.hidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = "Toggle Visibility",
                    tint = if (cat.hidden) IpvioColors.Danger else IpvioColors.Accent,
                    modifier = Modifier.size(18.dp)
                )
            }

            if (!cat.isGenre) {
                IconButton(onClick = onMoveUp, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Move Up", tint = IpvioColors.TextSecondary)
                }
                IconButton(onClick = onMoveDown, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Move Down", tint = IpvioColors.TextSecondary)
                }
            }
        }
    }
}

@Composable
private fun FullCategoriesManagerDialog(
    state: UiState,
    onSelectArea: (String) -> Unit,
    onToggleHidden: (ManagedCategory) -> Unit,
    onToggleFav: (ManagedCategory) -> Unit,
    onMove: (ManagedCategory, String) -> Unit,
    onDismiss: () -> Unit
) {
    val isAr = state.isAr
    var filterQuery by remember { mutableStateOf("") }
    var visibilityFilter by remember { mutableIntStateOf(0) } // 0 = All, 1 = Visible, 2 = Hidden

    val filtered = remember(state.managedCategories, filterQuery, visibilityFilter) {
        state.managedCategories.filter { cat ->
            val matchesVis = when (visibilityFilter) {
                1 -> !cat.hidden
                2 -> cat.hidden
                else -> true
            }
            val matchesQuery = filterQuery.isBlank() ||
                cat.displayName.contains(filterQuery.trim(), ignoreCase = true) ||
                cat.group.contains(filterQuery.trim(), ignoreCase = true)
            matchesVis && matchesQuery
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.88f),
            shape = RoundedCornerShape(24.dp),
            color = IpvioColors.Surface,
            border = BorderStroke(1.dp, IpvioColors.Hairline)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isAr) "إدارة وترتيب تصنيفات التلفزيون" else "TV Categories Manager",
                        color = IpvioColors.TextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = IpvioColors.TextSecondary)
                    }
                }

                // Exact server areas: "live" | "movie" (singular!) | "series"
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "live" to (if (isAr) "مباشر" else "Live"),
                        "movie" to (if (isAr) "أفلام" else "Movies"),
                        "series" to (if (isAr) "مسلسلات" else "Series")
                    ).forEach { (area, label) ->
                        FilterChip(
                            selected = state.managedArea == area,
                            onClick = { onSelectArea(area) },
                            label = { Text(label, fontWeight = if (state.managedArea == area) FontWeight.Bold else FontWeight.Normal) }
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))

                OutlinedTextField(
                    value = filterQuery,
                    onValueChange = { filterQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = IpvioColors.Accent) },
                    trailingIcon = {
                        if (filterQuery.isNotEmpty()) {
                            IconButton(onClick = { filterQuery = "" }) {
                                Icon(Icons.Rounded.Clear, contentDescription = "Clear")
                            }
                        }
                    },
                    placeholder = {
                        Text(if (isAr) "ابحث في التصنيفات..." else "Filter categories...", fontSize = 13.sp)
                    }
                )

                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = visibilityFilter == 0,
                        onClick = { visibilityFilter = 0 },
                        label = { Text(if (isAr) "الكل (${state.managedCategories.size})" else "All (${state.managedCategories.size})") }
                    )
                    FilterChip(
                        selected = visibilityFilter == 1,
                        onClick = { visibilityFilter = 1 },
                        label = { Text(if (isAr) "الظاهرة" else "Visible") }
                    )
                    FilterChip(
                        selected = visibilityFilter == 2,
                        onClick = { visibilityFilter = 2 },
                        label = { Text(if (isAr) "المخفية (${state.managedCategories.count { it.hidden }})" else "Hidden (${state.managedCategories.count { it.hidden }})") }
                    )
                }

                Spacer(Modifier.height(8.dp))

                if (state.isLoadingManagedCats && state.managedCategories.isEmpty()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = IpvioColors.Accent)
                    }
                } else if (filtered.isEmpty()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(
                            text = if (isAr) "لا توجد تصنيفات مطابقة" else "No matching categories",
                            color = IpvioColors.TextMuted
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filtered, key = { "${state.managedArea}_${it.isGenre}_${it.group}" }) { cat ->
                            ManagedCategoryRow(
                                cat = cat,
                                area = state.managedArea,
                                isAr = isAr,
                                onToggleFav = { onToggleFav(cat) },
                                onToggleHidden = { onToggleHidden(cat) },
                                onMoveUp = { onMove(cat, "up") },
                                onMoveDown = { onMove(cat, "down") }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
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

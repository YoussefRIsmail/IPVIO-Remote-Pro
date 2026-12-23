package com.ipvio.remote.pro.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalClipboardManager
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
import com.ipvio.remote.pro.data.ReleaseUpdateInfo
import com.ipvio.remote.pro.data.UpdateChecker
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
    onRestoreBackupJson: ((String) -> Unit)? = null,
    onBatchSetCatsHidden: (area: String, groups: List<String>, hidden: Boolean) -> Unit = { _, _, _ -> },
    onSaveSnapshot: () -> Unit = {},
    onRestoreSnapshot: () -> Unit = {}
) {
    val isAr = state.isAr
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var renamingPl by remember { mutableStateOf<PlaylistItem?>(null) }
    var editingXtreamPl by remember { mutableStateOf<PlaylistItem?>(null) }
    var deletingPl by remember { mutableStateOf<PlaylistItem?>(null) }
    var adultPinTargetHide by remember { mutableStateOf<Boolean?>(null) }
    var showFullCategoriesModal by remember { mutableStateOf(false) }
    var showPlaylistsModal by remember { mutableStateOf(false) }
    var showAddPlaylistModal by remember { mutableStateOf(false) }
    var aboutExpanded by remember { mutableStateOf(false) }
    var tvLangExpanded by remember { mutableStateOf(false) }
    var availableUpdate by remember { mutableStateOf<ReleaseUpdateInfo?>(null) }
    var checkingUpdate by remember { mutableStateOf(false) }
    var showUpdateDialog by remember { mutableStateOf(false) }

    if (BuildConfig.ENABLE_GITHUB_UPDATE_CHECK) {
        LaunchedEffect(Unit) {
            availableUpdate = UpdateChecker.checkLatestRelease()
        }
    }

    if (showUpdateDialog && availableUpdate != null) {
        val upd = availableUpdate!!
        val targetUrl = upd.apkDownloadUrl?.takeIf { it.isNotBlank() } ?: upd.htmlUrl
        AlertDialog(
            onDismissRequest = { showUpdateDialog = false },
            containerColor = IpvioColors.Surface,
            title = {
                Text(
                    text = if (isAr) "تحديث جديد متاح" else "Update Available",
                    color = IpvioColors.TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = ltrIsolate("v${BuildConfig.VERSION_NAME}  →  ${upd.tagName}"),
                        color = IpvioColors.Accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (upd.body.isNotBlank()) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 220.dp),
                            shape = RoundedCornerShape(10.dp),
                            color = IpvioColors.SurfaceRaised,
                            border = BorderStroke(1.dp, IpvioColors.Hairline)
                        ) {
                            Text(
                                text = upd.body,
                                modifier = Modifier
                                    .padding(10.dp)
                                    .verticalScroll(rememberScrollState()),
                                color = IpvioColors.TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showUpdateDialog = false
                        runCatching {
                            context.startActivity(
                                android.content.Intent(
                                    android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse(targetUrl)
                                )
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = IpvioColors.Accent,
                        contentColor = IpvioColors.FocusInk
                    )
                ) {
                    Text(if (isAr) "تحديث الآن" else "Download Update", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showUpdateDialog = false }) {
                    Text(if (isAr) "لاحقاً" else "Later", color = IpvioColors.TextSecondary)
                }
            }
        )
    }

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
            showAddPlaylistModal = true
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
            onBatchSetHidden = { groups, hidden -> onBatchSetCatsHidden(state.managedArea, groups, hidden) },
            onDismiss = { showFullCategoriesModal = false }
        )
    }

    if (showPlaylistsModal) {
        PlaylistsSheetDialog(
            state = state,
            onRefresh = onRefreshPlaylists,
            onSwitchPlaylist = onSwitchPlaylist,
            onPinPrimaryPlaylist = onPinPrimaryPlaylist,
            onReturnToPrimary = onReturnToPrimary,
            onRenameClick = { renamingPl = it },
            onEditXtreamClick = { editingXtreamPl = it },
            onDeleteClick = { deletingPl = it },
            onDismiss = { showPlaylistsModal = false }
        )
    }

    if (showAddPlaylistModal) {
        AddPlaylistSheetDialog(
            isAr = isAr,
            isSending = state.isSendingPlaylist,
            addType = addType,
            onSelectType = { addType = it },
            plName = plName,
            onNameChange = { plName = it },
            m3uUrl = m3uUrl,
            onM3uUrlChange = { m3uUrl = it },
            xtHost = xtHost,
            onXtHostChange = { xtHost = it },
            xtUser = xtUser,
            onXtUserChange = { xtUser = it },
            xtPass = xtPass,
            onXtPassChange = { xtPass = it },
            stPortal = stPortal,
            onStPortalChange = { stPortal = it },
            stMac = stMac,
            onStMacChange = { stMac = it },
            onSubmit = {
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
                showAddPlaylistModal = false
            },
            onDismiss = { showAddPlaylistModal = false }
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
            .padding(horizontal = 14.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Card 1 — Quick TV Hub (only when connected)
        if (state.isConnected) {
            item {
                SectionCard(modifier = Modifier.fillMaxWidth()) {
                    val activePl = state.activePlaylist
                    val hasPrimary = state.primaryPlaylistIndex >= 0 || state.primaryPlaylistHost.isNotBlank()
                    val onPrimary = activePl != null && (
                        activePl.index == state.primaryPlaylistIndex ||
                            (state.primaryPlaylistHost.isNotBlank() && activePl.host == state.primaryPlaylistHost)
                        )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { showPlaylistsModal = true },
                            shape = RoundedCornerShape(10.dp),
                            color = IpvioColors.SurfaceRaised,
                            border = BorderStroke(1.dp, if (onPrimary) IpvioColors.KeyYellow.copy(alpha = 0.6f) else IpvioColors.Hairline)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusDot(color = IpvioColors.Accent, size = 7.dp)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = ltrIsolate(
                                        (if (onPrimary) "★ " else "") + (activePl?.name ?: state.currentDevice?.name ?: "IPVIO TV")
                                    ),
                                    color = IpvioColors.TextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (state.tvLangs.available.isNotEmpty()) {
                            val curLangLabel = state.tvLangs.available
                                .firstOrNull { it.code == state.tvLangs.current }
                                ?.name?.ifBlank { state.tvLangs.current }
                                ?: state.tvLangs.current.ifBlank { if (isAr) "اللغة" else "TV Lang" }
                            Box {
                                Surface(
                                    modifier = Modifier.clickable { tvLangExpanded = true },
                                    shape = RoundedCornerShape(10.dp),
                                    color = IpvioColors.AccentTint,
                                    border = BorderStroke(1.dp, IpvioColors.Accent.copy(alpha = 0.5f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Rounded.Translate,
                                            contentDescription = if (isAr) "لغة التلفزيون" else "TV Language",
                                            tint = IpvioColors.Accent,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = curLangLabel,
                                            color = IpvioColors.Accent,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = tvLangExpanded,
                                    onDismissRequest = { tvLangExpanded = false }
                                ) {
                                    state.tvLangs.available.forEach { tl ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = tl.name.ifBlank { tl.code },
                                                    fontWeight = if (state.tvLangs.current == tl.code) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (state.tvLangs.current == tl.code) IpvioColors.Accent else IpvioColors.TextPrimary
                                                )
                                            },
                                            onClick = {
                                                tvLangExpanded = false
                                                onSelectTvLanguage(tl.code)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (hasPrimary && !onPrimary) {
                        Spacer(Modifier.height(6.dp))
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onReturnToPrimary() },
                            shape = RoundedCornerShape(10.dp),
                            color = IpvioColors.AccentTint,
                            border = BorderStroke(1.dp, IpvioColors.Accent.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Rounded.Star, contentDescription = null, tint = IpvioColors.KeyYellow, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = if (isAr) "الرجوع للقائمة الأساسية" else "Return to Primary Playlist",
                                    color = IpvioColors.Accent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CompactActionTile(
                            modifier = Modifier.weight(1f),
                            icon = Icons.Rounded.Category,
                            label = if (isAr) "التصنيفات (${state.managedCategories.size})" else "Categories (${state.managedCategories.size})",
                            onClick = {
                                onLoadManagedCats(state.managedArea)
                                showFullCategoriesModal = true
                            }
                        )
                        CompactActionTile(
                            modifier = Modifier.weight(1f),
                            icon = Icons.Rounded.QueueMusic,
                            label = if (isAr) "القوائم (${state.playlists.size})" else "Playlists (${state.playlists.size})",
                            onClick = {
                                onRefreshPlaylists()
                                showPlaylistsModal = true
                            }
                        )
                        CompactActionTile(
                            modifier = Modifier.weight(1f),
                            icon = Icons.Rounded.AddCircleOutline,
                            label = if (isAr) "إضافة قائمة +" else "Add Playlist +",
                            accent = true,
                            onClick = { showAddPlaylistModal = true }
                        )
                    }
                }
            }
        }

        // Card 2 — Appearance & Language (2 compact rows: segmented AR/EN + horizontal LazyRow of 5 themes)
        item {
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isAr) "لغة التطبيق" else "App Language",
                        color = IpvioColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            val selected = state.appLanguage == lang
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onSelectAppLanguage(lang) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) IpvioColors.AccentTint else IpvioColors.SurfaceRaised,
                                border = BorderStroke(1.dp, if (selected) IpvioColors.Accent else IpvioColors.Hairline)
                            ) {
                                Text(
                                    text = if (isAr) lang.labelAr else lang.labelEn,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    color = if (selected) IpvioColors.Accent else IpvioColors.TextSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(AppThemeId.entries, key = { it.id }) { t ->
                        val selected = state.themeId == t
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { onSelectTheme(t) },
                            shape = RoundedCornerShape(20.dp),
                            color = if (selected) IpvioColors.AccentTint else IpvioColors.SurfaceRaised,
                            border = BorderStroke(1.dp, if (selected) IpvioColors.Accent else IpvioColors.Hairline)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(t.swatch)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isAr) t.titleAr else t.titleEn,
                                    color = if (selected) IpvioColors.Accent else IpvioColors.TextPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // Card 3 — Remote & Notifications (1 compact card: 7 switches + inline Test button)
        item {
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = IpvioColors.Accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isAr) "الريموت والإشعارات" else "Remote & Alerts",
                            color = IpvioColors.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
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
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier.height(30.dp),
                        border = BorderStroke(1.dp, IpvioColors.Accent),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = if (isAr) "تجربة" else "Test",
                            color = IpvioColors.Accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                SettingSwitchRow(
                    title = if (isAr) "ريموت سريع في شاشة القفل والإشعارات" else "Quick Remote Notification",
                    checked = state.quickRemoteNotif,
                    onToggle = onToggleQuickRemoteNotif
                )
                HorizontalDivider(thickness = 0.5.dp, color = IpvioColors.Hairline)
                SettingSwitchRow(
                    title = if (isAr) "تنبيهات المباريات ومؤقت النوم" else "Match Kickoff & Sleep Alerts",
                    checked = state.smartAlertsNotif,
                    onToggle = onToggleSmartAlertsNotif
                )
                HorizontalDivider(thickness = 0.5.dp, color = IpvioColors.Hairline)
                SettingSwitchRow(
                    title = if (isAr) "اتصال تلقائي عند الفتح" else "Auto-connect on launch",
                    checked = state.autoConnect,
                    onToggle = onToggleAutoConnect
                )
                HorizontalDivider(thickness = 0.5.dp, color = IpvioColors.Hairline)
                SettingSwitchRow(
                    title = if (isAr) "اهتزاز لمسي للأزرار (Haptics)" else "Tactile Haptic Feedback",
                    checked = state.hapticsEnabled,
                    onToggle = onToggleHaptics
                )
                HorizontalDivider(thickness = 0.5.dp, color = IpvioColors.Hairline)
                SettingSwitchRow(
                    title = if (isAr) "إبقاء الشاشة مضاءة" else "Keep Screen Awake",
                    checked = state.keepScreenOn,
                    onToggle = onToggleKeepScreenOn
                )
                HorizontalDivider(thickness = 0.5.dp, color = IpvioColors.Hairline)
                SettingSwitchRow(
                    title = if (isAr) "التحكم بصوت التلفزيون من أزرار الهاتف" else "Hardware Volume Buttons Control TV",
                    checked = state.hardwareVolumeControl,
                    onToggle = onToggleHardwareVolume
                )
                HorizontalDivider(thickness = 0.5.dp, color = IpvioColors.Hairline)
                SettingSwitchRow(
                    title = if (isAr) "وضع لوحة اللمس (Touchpad)" else "Swipe Touchpad Mode",
                    checked = state.touchpadMode,
                    onToggle = onToggleTouchpad
                )
            }
        }

        // Card 4 — Privacy, Data & Connection
        item {
            SectionCard {
                if (state.isConnected) {
                    SettingSwitchRow(
                        title = if (isAr) "الرقابة العائلية (+18)" else "Parental Filter (+18)",
                        subtitle = if (state.adultState.pinSet) {
                            if (isAr) "محمي برمز PIN" else "PIN protected"
                        } else "",
                        checked = state.adultState.hidden,
                        onToggle = {
                            val nextHide = !state.adultState.hidden
                            if (state.adultState.pinSet) adultPinTargetHide = nextHide
                            else onSetAdultHidden(nextHide, "")
                        }
                    )
                    HorizontalDivider(thickness = 0.5.dp, color = IpvioColors.Hairline)
                    Spacer(Modifier.height(6.dp))
                }
                if (onBuildBackupJson != null && onRestoreBackupJson != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (isAr) "النسخ الاحتياطي (JSON)" else "Backup (JSON)",
                            color = IpvioColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = { exportBackupLauncher.launch("ipvio-remote-pro-backup.json") },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                modifier = Modifier.height(32.dp),
                                border = BorderStroke(1.dp, IpvioColors.Accent),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(14.dp), tint = IpvioColors.Accent)
                                Spacer(Modifier.width(4.dp))
                                Text(if (isAr) "تصدير" else "Export", color = IpvioColors.Accent, fontSize = 11.sp)
                            }
                            OutlinedButton(
                                onClick = { importBackupLauncher.launch(arrayOf("application/json", "text/plain")) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                modifier = Modifier.height(32.dp),
                                border = BorderStroke(1.dp, IpvioColors.Hairline),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(14.dp), tint = IpvioColors.TextPrimary)
                                Spacer(Modifier.width(4.dp))
                                Text(if (isAr) "استيراد" else "Import", color = IpvioColors.TextPrimary, fontSize = 11.sp)
                            }
                        }
                    }
                }
                if (state.isConnected) {
                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider(thickness = 0.5.dp, color = IpvioColors.Hairline)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onSaveSnapshot,
                            enabled = !state.isRunningSnapshot,
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isAr) "حفظ لقطة" else "Save Snapshot", fontSize = 11.sp, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onRestoreSnapshot,
                            enabled = state.hasDeviceSnapshot && !state.isRunningSnapshot,
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            border = BorderStroke(
                                1.dp,
                                if (state.hasDeviceSnapshot) IpvioColors.Accent else IpvioColors.Hairline
                            ),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            if (state.isRunningSnapshot) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(13.dp),
                                    strokeWidth = 2.dp,
                                    color = IpvioColors.Accent
                                )
                            } else {
                                Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(14.dp))
                            }
                            Spacer(Modifier.width(4.dp))
                            Text(if (isAr) "استعادة" else "Restore Snapshot", fontSize = 11.sp, maxLines = 1)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onDisconnect,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp),
                        border = BorderStroke(1.dp, IpvioColors.Danger),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Rounded.LinkOff, contentDescription = null, tint = IpvioColors.Danger, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isAr) "قطع الاتصال بالتلفزيون" else "Disconnect TV",
                            color = IpvioColors.Danger,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Card 5 — About, Developer & Support (Collapsible, collapsed by default)
        item {
            val clipboard = LocalClipboardManager.current
            val devPhone = "01019584594"
            val devEmail = "yousefzaky25@outlook.com"
            SectionCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { aboutExpanded = !aboutExpanded },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = ltrIsolate("IPVIO Remote Pro v${BuildConfig.VERSION_NAME}"),
                                color = IpvioColors.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (BuildConfig.ENABLE_GITHUB_UPDATE_CHECK && availableUpdate != null) {
                                Spacer(Modifier.width(6.dp))
                                StatusDot(color = IpvioColors.Accent, size = 7.dp)
                            }
                        }
                        Text(
                            text = "En. Youssef Reda",
                            color = IpvioColors.Accent,
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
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
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.Rounded.Chat, contentDescription = "WhatsApp", tint = IpvioColors.Accent, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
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
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.Rounded.Call, contentDescription = "Call", tint = IpvioColors.TextPrimary, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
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
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.Rounded.Email, contentDescription = "Email", tint = IpvioColors.TextPrimary, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = {
                                clipboard.setText(androidx.compose.ui.text.AnnotatedString(devPhone))
                                android.widget.Toast.makeText(
                                    context,
                                    if (isAr) "تم نسخ رقم فودافون كاش" else "Vodafone Cash number copied",
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy Vodafone Cash", tint = IpvioColors.KeyYellow, modifier = Modifier.size(17.dp))
                        }
                        Icon(
                            imageVector = if (aboutExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (aboutExpanded) "Collapse" else "Expand",
                            tint = IpvioColors.TextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                AnimatedVisibility(visible = aboutExpanded) {
                    Column(modifier = Modifier.padding(top = 10.dp)) {
                        HorizontalDivider(thickness = 0.5.dp, color = IpvioColors.Hairline)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = if (isAr)
                                "إخلاء مسؤولية: هذا التطبيق ريموت تحكم محلي عبر الـ Wi-Fi فقط، ولا يستضيف أو يوفّر أو يبيع أي قنوات أو أفلام أو قوائم تشغيل."
                            else
                                "Disclaimer: IPVIO Remote Pro is a local Wi-Fi remote control companion app only. It does not host, provide, or sell any media content, channels, or playlists.",
                            color = IpvioColors.TextSecondary,
                            fontSize = 11.sp
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = ltrIsolate("© 2026 En. Youssef Reda — All Rights Reserved"),
                            color = IpvioColors.TextMuted,
                            fontSize = 11.sp
                        )
                        Text(
                            text = ltrIsolate("WhatsApp: +201019584594 • $devEmail"),
                            color = IpvioColors.TextSecondary,
                            fontSize = 11.sp
                        )
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = IpvioColors.SurfaceRaised,
                            border = BorderStroke(1.dp, IpvioColors.Hairline)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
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
                                        fontSize = 10.sp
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
                                    Text(if (isAr) "نسخ" else "Copy", color = IpvioColors.Accent, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                }
                            }
                        }
                        if (BuildConfig.ENABLE_GITHUB_UPDATE_CHECK) {
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = {
                                    if (availableUpdate != null) {
                                        showUpdateDialog = true
                                    } else if (!checkingUpdate) {
                                        checkingUpdate = true
                                        scope.launch {
                                            val found = UpdateChecker.checkLatestRelease()
                                            checkingUpdate = false
                                            availableUpdate = found
                                            if (found != null) {
                                                showUpdateDialog = true
                                            } else {
                                                android.widget.Toast.makeText(
                                                    context,
                                                    if (isAr) "أنت تستخدم أحدث إصدار حالياً" else "You are on the latest version",
                                                    android.widget.Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(36.dp),
                                border = BorderStroke(1.dp, if (availableUpdate != null) IpvioColors.Accent else IpvioColors.Hairline),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                            ) {
                                if (checkingUpdate) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp,
                                        color = IpvioColors.Accent
                                    )
                                    Spacer(Modifier.width(6.dp))
                                } else if (availableUpdate != null) {
                                    StatusDot(color = IpvioColors.Accent, size = 7.dp)
                                    Spacer(Modifier.width(6.dp))
                                } else {
                                    Icon(
                                        Icons.Rounded.SystemUpdate,
                                        contentDescription = null,
                                        tint = IpvioColors.Accent,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                }
                                Text(
                                    text = if (availableUpdate != null) {
                                        if (isAr) "تحديث جديد متاح (${availableUpdate!!.tagName})" else "Update Available (${availableUpdate!!.tagName})"
                                    } else {
                                        if (isAr) "التحقق من التحديثات" else "Check for Updates"
                                    },
                                    color = if (availableUpdate != null) IpvioColors.Accent else IpvioColors.TextPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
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
private fun CompactActionTile(
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    accent: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(56.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(14.dp),
        color = if (accent) IpvioColors.AccentTint else IpvioColors.SurfaceRaised,
        border = BorderStroke(1.dp, if (accent) IpvioColors.Accent else IpvioColors.Hairline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (accent) IpvioColors.Accent else IpvioColors.TextPrimary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = label,
                color = if (accent) IpvioColors.Accent else IpvioColors.TextPrimary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PlaylistsSheetDialog(
    state: UiState,
    onRefresh: () -> Unit,
    onSwitchPlaylist: (Int) -> Unit,
    onPinPrimaryPlaylist: (PlaylistItem) -> Unit,
    onReturnToPrimary: () -> Unit,
    onRenameClick: (PlaylistItem) -> Unit,
    onEditXtreamClick: (PlaylistItem) -> Unit,
    onDeleteClick: (PlaylistItem) -> Unit,
    onDismiss: () -> Unit
) {
    val isAr = state.isAr
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.84f),
            shape = RoundedCornerShape(22.dp),
            color = IpvioColors.Surface,
            border = BorderStroke(1.dp, IpvioColors.Hairline)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isAr) "إدارة القوائم والاشتراكات" else "TV Playlists & Subscriptions",
                        color = IpvioColors.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onRefresh) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = IpvioColors.Accent)
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = IpvioColors.TextSecondary)
                        }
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
                        Text(if (isAr) "الرجوع فوراً للقائمة الأساسية" else "Return to Primary Playlist", fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(Modifier.height(8.dp))
                val pingScope = rememberCoroutineScope()
                val pingClient = remember {
                    okhttp3.OkHttpClient.Builder()
                        .connectTimeout(4, java.util.concurrent.TimeUnit.SECONDS)
                        .readTimeout(4, java.util.concurrent.TimeUnit.SECONDS)
                        .build()
                }
                val pingStates = remember { mutableStateMapOf<Int, String>() }
                val pingingSet = remember { mutableStateMapOf<Int, Boolean>() }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.playlists, key = { it.index }) { pl ->
                        val isPrimary = pl.index == state.primaryPlaylistIndex ||
                            (state.primaryPlaylistHost.isNotBlank() && pl.host == state.primaryPlaylistHost)
                        val pingLabel = pingStates[pl.index]
                        val isPinging = pingingSet[pl.index] == true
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
                                            if (pl.host.isNotBlank()) add(pl.host)
                                            if (pl.user.isNotBlank()) add(pl.user)
                                        }.joinToString(" • ")
                                        Text(
                                            text = ltrIsolate(sub),
                                            color = IpvioColors.TextMuted,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (!pingLabel.isNullOrBlank()) {
                                            Spacer(Modifier.height(3.dp))
                                            val isOnline = pingLabel.startsWith("Online")
                                            Text(
                                                text = ltrIsolate(pingLabel),
                                                color = if (isOnline) IpvioColors.Accent else IpvioColors.Danger,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            val rawTarget = pl.server.ifBlank { pl.host }.trim()
                                            if (rawTarget.isNotBlank() && !isPinging) {
                                                val url = if (rawTarget.startsWith("http://", ignoreCase = true) ||
                                                    rawTarget.startsWith("https://", ignoreCase = true)
                                                ) rawTarget else "http://$rawTarget"
                                                pingingSet[pl.index] = true
                                                pingScope.launch {
                                                    val resultLabel = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                                        runCatching {
                                                            val start = System.currentTimeMillis()
                                                            val headReq = okhttp3.Request.Builder().url(url).head().build()
                                                            val code = pingClient.newCall(headReq).execute().use { it.code }
                                                            val finalCode = if (code == 405 || code == 403) {
                                                                val getReq = okhttp3.Request.Builder().url(url).get().build()
                                                                pingClient.newCall(getReq).execute().use { it.code }
                                                            } else code
                                                            val ms = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                                                            if (finalCode in 200..499) "Online • ${ms}ms" else "Unreachable"
                                                        }.getOrDefault("Unreachable")
                                                    }
                                                    pingStates[pl.index] = resultLabel
                                                    pingingSet[pl.index] = false
                                                }
                                            }
                                        },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        if (isPinging) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(14.dp),
                                                strokeWidth = 2.dp,
                                                color = IpvioColors.Accent
                                            )
                                        } else {
                                            Icon(
                                                Icons.Rounded.Speed,
                                                contentDescription = if (isAr) "فحص الاتصال" else "Ping playlist",
                                                tint = IpvioColors.AccentSoft,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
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
                                        Text(if (isAr) "أساسية" else "Primary", color = IpvioColors.KeyYellow, fontSize = 11.sp)
                                    }
                                    TextButton(onClick = { onRenameClick(pl) }) {
                                        Text(if (isAr) "تسمية" else "Rename", fontSize = 11.sp)
                                    }
                                    if (pl.isXtream) {
                                        TextButton(onClick = { onEditXtreamClick(pl) }) {
                                            Text("Xtream", fontSize = 11.sp, color = IpvioColors.AccentSoft)
                                        }
                                    }
                                    IconButton(onClick = { onDeleteClick(pl) }, modifier = Modifier.size(32.dp)) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = IpvioColors.Danger, modifier = Modifier.size(18.dp))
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

@Composable
private fun AddPlaylistSheetDialog(
    isAr: Boolean,
    isSending: Boolean,
    addType: Int,
    onSelectType: (Int) -> Unit,
    plName: String,
    onNameChange: (String) -> Unit,
    m3uUrl: String,
    onM3uUrlChange: (String) -> Unit,
    xtHost: String,
    onXtHostChange: (String) -> Unit,
    xtUser: String,
    onXtUserChange: (String) -> Unit,
    xtPass: String,
    onXtPassChange: (String) -> Unit,
    stPortal: String,
    onStPortalChange: (String) -> Unit,
    stMac: String,
    onStMacChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .wrapContentHeight(),
            shape = RoundedCornerShape(22.dp),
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
                        text = if (isAr) "إضافة قائمة جديدة للتلفزيون" else "Send New Playlist to TV",
                        color = IpvioColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = IpvioColors.TextSecondary)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = addType == 0, onClick = { onSelectType(0) }, label = { Text("M3U URL") })
                    FilterChip(selected = addType == 1, onClick = { onSelectType(1) }, label = { Text("Xtream") })
                    FilterChip(selected = addType == 2, onClick = { onSelectType(2) }, label = { Text("Stalker") })
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = plName,
                    onValueChange = onNameChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(if (isAr) "اسم القائمة (اختياري)" else "Playlist Name (optional)") }
                )
                Spacer(Modifier.height(8.dp))
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        when (addType) {
                            0 -> OutlinedTextField(
                                value = m3uUrl,
                                onValueChange = onM3uUrlChange,
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                label = { Text("http://.../playlist.m3u") }
                            )
                            1 -> {
                                OutlinedTextField(
                                    value = xtHost,
                                    onValueChange = onXtHostChange,
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    label = { Text("Server (http://host:port)") }
                                )
                                OutlinedTextField(
                                    value = xtUser,
                                    onValueChange = onXtUserChange,
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    label = { Text("Username") }
                                )
                                OutlinedTextField(
                                    value = xtPass,
                                    onValueChange = onXtPassChange,
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    label = { Text("Password") },
                                    visualTransformation = PasswordVisualTransformation()
                                )
                            }
                            else -> {
                                OutlinedTextField(
                                    value = stPortal,
                                    onValueChange = onStPortalChange,
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    label = { Text("Portal URL (http://.../c/)") }
                                )
                                OutlinedTextField(
                                    value = stMac,
                                    onValueChange = onStMacChange,
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    label = { Text("MAC (00:1A:79:...)") }
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onSubmit,
                    enabled = !isSending,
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
    onBatchSetHidden: (groups: List<String>, hidden: Boolean) -> Unit = { _, _ -> },
    onDismiss: () -> Unit
) {
    val isAr = state.isAr
    var filterQuery by remember { mutableStateOf("") }
    var visibilityFilter by remember { mutableIntStateOf(0) } // 0 = All, 1 = Visible, 2 = Hidden
    var selectedPrefixGroup by remember { mutableStateOf<Pair<String, List<String>>?>(null) }

    val prefixBuckets = remember(state.managedCategories) {
        val map = LinkedHashMap<String, MutableList<String>>()
        for (cat in state.managedCategories) {
            val raw = cat.displayName.trim()
            val sepIdx = raw.indexOfFirst { it == '|' || it == '-' || it == ':' }
            if (sepIdx > 0) {
                val pref = raw.substring(0, sepIdx).trim().uppercase()
                if (pref.length in 2..8) {
                    map.getOrPut(pref) { mutableListOf() }.add(cat.group)
                }
            }
        }
        map.entries
            .filter { it.value.size >= 2 }
            .sortedByDescending { it.value.size }
            .map { it.key to it.value.distinct() }
    }

    selectedPrefixGroup?.let { (prefix, groups) ->
        AlertDialog(
            onDismissRequest = { selectedPrefixGroup = null },
            containerColor = IpvioColors.Surface,
            title = {
                Text(
                    text = if (isAr) "إدارة مجموعة ${ltrIsolate("$prefix (${groups.size})")}" else "Manage Group $prefix (${groups.size})",
                    color = IpvioColors.TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (isAr)
                        "اختر إجراءً لتطبيقه على جميع تصنيفات $prefix (${groups.size}) في هذا القسم."
                    else
                        "Apply visibility action to all ${groups.size} categories starting with $prefix.",
                    color = IpvioColors.TextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            onBatchSetHidden(groups, true)
                            selectedPrefixGroup = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = IpvioColors.Danger)
                    ) {
                        Text(if (isAr) "إخفاء المجموعة" else "Hide All", fontSize = 12.sp)
                    }
                    Button(
                        onClick = {
                            onBatchSetHidden(groups, false)
                            selectedPrefixGroup = null
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = IpvioColors.Accent,
                            contentColor = IpvioColors.FocusInk
                        )
                    ) {
                        Text(if (isAr) "إظهار المجموعة" else "Show All", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedPrefixGroup = null }) {
                    Text(if (isAr) "إلغاء" else "Cancel", color = IpvioColors.TextSecondary)
                }
            }
        )
    }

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

                if (prefixBuckets.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(prefixBuckets, key = { it.first }) { (prefix, groups) ->
                            SuggestionChip(
                                onClick = { selectedPrefixGroup = prefix to groups },
                                label = {
                                    Text(
                                        text = ltrIsolate("$prefix (${groups.size})"),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            )
                        }
                    }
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
    subtitle: String = "",
    checked: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clickable { onToggle() }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = IpvioColors.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    color = IpvioColors.TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            modifier = Modifier.scale(0.86f),
            colors = SwitchDefaults.colors(
                checkedThumbColor = IpvioColors.FocusInk,
                checkedTrackColor = IpvioColors.Accent
            )
        )
    }
}

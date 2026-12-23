package com.ipvio.remote.pro

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.ipvio.remote.pro.ui.components.StatusDot
import com.ipvio.remote.pro.ui.components.ltrIsolate
import com.ipvio.remote.pro.ui.screens.ConnectScreen
import com.ipvio.remote.pro.ui.screens.RemoteScreen
import com.ipvio.remote.pro.ui.screens.SearchScreen
import com.ipvio.remote.pro.ui.screens.SetupScreen
import com.ipvio.remote.pro.ui.theme.IpvioColors
import com.ipvio.remote.pro.ui.theme.IpvioRemoteTheme
import com.ipvio.remote.pro.vm.AppTab
import com.ipvio.remote.pro.vm.RemoteViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: RemoteViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)

        handleIncomingIntent(intent)

        setContent {
            val state by viewModel.uiState.collectAsState()
            val context = LocalContext.current

            // Prompt Android 13+ notification permission cleanly after connecting (not blindly on cold start)
            val notifPermLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { _ -> }

            LaunchedEffect(state.isConnected, state.quickRemoteNotif, state.smartAlertsNotif) {
                if (state.isConnected &&
                    (state.quickRemoteNotif || state.smartAlertsNotif) &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                    PackageManager.PERMISSION_GRANTED
                ) {
                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }

            LaunchedEffect(state.keepScreenOn) {
                if (state.keepScreenOn) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            val layoutDir = if (state.isAr) LayoutDirection.Rtl else LayoutDirection.Ltr

            IpvioRemoteTheme(themeId = state.themeId) {
                CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
                    IpvioRemoteProApp(vm = viewModel)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(EXTRA_OPEN_REMOTE_TAB, false)) {
            viewModel.selectTab(AppTab.REMOTE)
        }
        if (intent.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            intent.getStringExtra(Intent.EXTRA_TEXT)?.let { shared ->
                viewModel.handleSharedText(shared)
            }
            return
        }
        intent.dataString?.let { url ->
            viewModel.handleDeepLinkOrQr(url)
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> if (viewModel.onHardwareVolumeKey(true)) return true
            KeyEvent.KEYCODE_VOLUME_DOWN -> if (viewModel.onHardwareVolumeKey(false)) return true
        }
        return super.onKeyDown(keyCode, event)
    }

    companion object {
        const val EXTRA_OPEN_REMOTE_TAB = "extra_open_remote_tab"
    }
}

@Composable
fun IpvioRemoteProApp(vm: RemoteViewModel) {
    val state by vm.uiState.collectAsState()
    val isAr = state.isAr

    Scaffold(
        containerColor = IpvioColors.Background,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(IpvioColors.Background)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "IPVIO",
                                color = IpvioColors.Accent,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "Remote Pro",
                                color = IpvioColors.TextPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Persistent subtle connection status pill
                    Surface(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { vm.selectTab(AppTab.CONNECT) },
                        shape = CircleShape,
                        color = IpvioColors.Surface,
                        border = BorderStroke(
                            1.dp,
                            if (state.isConnected) IpvioColors.Accent.copy(alpha = 0.55f) else IpvioColors.Hairline
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusDot(
                                color = if (state.isConnected) IpvioColors.Accent else IpvioColors.Danger,
                                size = 8.dp
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = if (state.isConnected && state.currentDevice != null) {
                                    ltrIsolate("${state.currentDevice!!.host} • ${state.latencyMs}ms")
                                } else {
                                    if (isAr) "غير متصل" else "Offline"
                                },
                                color = IpvioColors.TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // Non-intrusive toast/error/reconnecting banner
                val bannerText = state.errorMessage
                    ?: state.statusMessage
                    ?: if (state.isReconnecting) {
                        if (isAr) "جاري إعادة الاتصال بالتلفزيون…" else "Reconnecting to TV…"
                    } else null
                val isErr = state.errorMessage != null
                AnimatedVisibility(visible = bannerText != null) {
                    if (bannerText != null) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp)
                                .clickable { vm.clearBanner() },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isErr) IpvioColors.Danger.copy(alpha = 0.18f) else IpvioColors.AccentTint,
                            border = BorderStroke(
                                1.dp,
                                if (isErr) IpvioColors.Danger else IpvioColors.Accent
                            )
                        ) {
                            Text(
                                text = bannerText,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                color = IpvioColors.TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = IpvioColors.Surface,
                tonalElevation = 0.dp
            ) {
                val tabs = listOf(
                    Triple(AppTab.CONNECT, if (isAr) "الاتصال" else "Connect", Icons.Rounded.WifiFind),
                    Triple(AppTab.REMOTE, if (isAr) "الريموت" else "Remote", Icons.Rounded.SettingsRemote),
                    Triple(AppTab.SEARCH, if (isAr) "البحث" else "Search", Icons.Rounded.Search),
                    Triple(AppTab.SETUP, if (isAr) "الإعدادات" else "Setup", Icons.Rounded.Tune)
                )
                tabs.forEach { (tab, label, icon) ->
                    val selected = state.activeTab == tab
                    NavigationBarItem(
                        selected = selected,
                        onClick = { vm.selectTab(tab) },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label, fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = IpvioColors.Accent,
                            selectedTextColor = IpvioColors.Accent,
                            indicatorColor = IpvioColors.AccentTint,
                            unselectedIconColor = IpvioColors.TextMuted,
                            unselectedTextColor = IpvioColors.TextMuted
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (state.activeTab) {
                AppTab.CONNECT -> ConnectScreen(
                    state = state,
                    onScan = vm::startScan,
                    onStopScan = vm::stopScan,
                    onOpenQr = { vm.setShowQrScanner(true) },
                    onCloseQr = { vm.setShowQrScanner(false) },
                    onQrScanned = vm::handleDeepLinkOrQr,
                    onSelectDiscovered = vm::promptPinForDiscovered,
                    onConnectSaved = vm::connectSaved,
                    onRemoveSaved = vm::removeSaved,
                    onManualConnect = { h, p, c -> vm.connectFromUi(h, p, c) },
                    onDismissPinPrompt = vm::dismissPinPrompt
                )

                AppTab.REMOTE -> RemoteScreen(
                    state = state,
                    onKey = { k, hold -> vm.sendKey(k, hold = hold) },
                    onPlayPause = vm::togglePlayPause,
                    onSkip = vm::skipSeconds,
                    onControl = vm::control,
                    onToggleTouchpad = vm::toggleTouchpadMode,
                    onSetSleepTimer = vm::setSleepTimer,
                    onSetSleepTimerSeconds = vm::setSleepTimerSeconds,
                    onAssignColourKey = vm::assignColourKey,
                    onGoConnect = { vm.selectTab(AppTab.CONNECT) }
                )

                AppTab.SEARCH -> SearchScreen(
                    state = state,
                    onQueryChange = vm::onSearchQueryChange,
                    onSelectSection = vm::selectSearchSection,
                    onToggleViewMode = vm::setSearchViewMode,
                    onSetEpgUpcoming = vm::setEpgUpcoming,
                    onSwitchPlaylist = vm::switchPlaylist,
                    onReturnToPrimary = vm::returnToPrimaryPlaylist,
                    onOpenMediaInfo = vm::openMediaInfo,
                    onCloseMediaInfo = vm::closeMediaInfo,
                    onPlayMedia = vm::playMedia,
                    onOpenCategory = vm::openCategory,
                    onLoadMoreCategory = vm::loadMoreCategory,
                    onCloseCategory = vm::closeCategory,
                    onToggleFav = vm::toggleFav,
                    onLoadSports = vm::loadSports,
                    onWatchSport = vm::watchSport,
                    onPinSport = vm::togglePinSport,
                    onSelectLeague = vm::loadSportTeams,
                    onToggleTeamFav = vm::toggleSportTeamFav,
                    onRefresh = vm::loadBrowseHome,
                    onGoConnect = { vm.selectTab(AppTab.CONNECT) }
                )

                AppTab.SETUP -> SetupScreen(
                    state = state,
                    onSelectTheme = vm::setTheme,
                    onSelectAppLanguage = vm::setAppLanguage,
                    onToggleAutoConnect = vm::toggleAutoConnect,
                    onToggleHaptics = vm::toggleHaptics,
                    onToggleKeepScreenOn = vm::toggleKeepScreenOn,
                    onToggleHardwareVolume = vm::toggleHardwareVolume,
                    onToggleTouchpad = vm::toggleTouchpadMode,
                    onToggleQuickRemoteNotif = vm::toggleQuickRemoteNotif,
                    onToggleSmartAlertsNotif = vm::toggleSmartAlertsNotif,
                    onSendTestNotif = vm::sendTestNotification,
                    onSelectTvLanguage = vm::setTvLanguage,
                    onSwitchPlaylist = vm::switchPlaylist,
                    onPinPrimaryPlaylist = vm::pinAsPrimaryPlaylist,
                    onReturnToPrimary = vm::returnToPrimaryPlaylist,
                    onRenamePlaylist = vm::renamePlaylist,
                    onUpdateXtreamCreds = vm::updateXtreamCreds,
                    onDeletePlaylist = vm::deletePlaylist,
                    onRefreshPlaylists = vm::loadPlaylists,
                    onSendM3u = vm::sendM3uPlaylist,
                    onSendXtream = vm::sendXtreamPlaylist,
                    onSendStalker = vm::sendStalkerPlaylist,
                    onLoadManagedCats = { vm.loadManagedCategories(it, silent = false) },
                    onToggleCatHidden = vm::toggleCategoryHidden,
                    onToggleCatFav = vm::toggleCategoryFav,
                    onMoveCat = vm::moveCategory,
                    onSetAdultHidden = vm::setAdultHidden,
                    onDisconnect = vm::disconnect,
                    onClearPendingSharedM3u = vm::clearPendingSharedM3u,
                    onBuildBackupJson = vm::buildBackupJson,
                    onRestoreBackupJson = vm::restoreBackupJson,
                    onBatchSetCatsHidden = vm::batchSetCategoriesHidden,
                    onSaveSnapshot = vm::saveLocalSnapshot,
                    onRestoreSnapshot = vm::restoreLocalSnapshot
                )
            }
        }
    }
}

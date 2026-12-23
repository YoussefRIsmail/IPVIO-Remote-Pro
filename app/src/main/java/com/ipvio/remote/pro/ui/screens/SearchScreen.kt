package com.ipvio.remote.pro.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ipvio.remote.pro.data.*
import com.ipvio.remote.pro.ui.components.PosterThumbnail
import com.ipvio.remote.pro.ui.theme.IpvioColors
import com.ipvio.remote.pro.vm.SearchSection
import com.ipvio.remote.pro.vm.UiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SearchScreen(
    state: UiState,
    onQueryChange: (String) -> Unit,
    onSelectSection: (SearchSection) -> Unit,
    onToggleViewMode: (SearchViewMode) -> Unit,
    onSetEpgUpcoming: (Boolean) -> Unit,
    onSwitchPlaylist: (Int) -> Unit,
    onReturnToPrimary: () -> Unit,
    onOpenMediaInfo: (MediaItem) -> Unit,
    onCloseMediaInfo: () -> Unit,
    onPlayMedia: (id: String, season: Int, episode: Int) -> Unit,
    onOpenCategory: (kind: String, group: String) -> Unit,
    onLoadMoreCategory: () -> Unit,
    onCloseCategory: () -> Unit,
    onToggleFav: (String) -> Unit,
    onLoadSports: (String) -> Unit,
    onWatchSport: (String) -> Unit,
    onPinSport: (String) -> Unit,
    onSelectLeague: (String) -> Unit,
    onToggleTeamFav: (String) -> Unit,
    onRefresh: () -> Unit,
    onGoConnect: () -> Unit
) {
    val isAr = state.isAr
    var showPlaylistSheet by remember { mutableStateOf(false) }

    if (!state.isConnected) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Button(
                onClick = onGoConnect,
                colors = ButtonDefaults.buttonColors(
                    containerColor = IpvioColors.Accent,
                    contentColor = IpvioColors.FocusInk
                )
            ) {
                Text(if (isAr) "اتصل بالتلفزيون لتصفح القنوات والأفلام" else "Connect to TV to browse & search")
            }
        }
        return
    }

    if (showPlaylistSheet) {
        ActivePlaylistPickerDialog(
            playlists = state.playlists,
            primaryIndex = state.primaryPlaylistIndex,
            primaryHost = state.primaryPlaylistHost,
            isAr = isAr,
            onSelect = {
                onSwitchPlaylist(it)
                showPlaylistSheet = false
            },
            onDismiss = { showPlaylistSheet = false }
        )
    }

    if (state.selectedMediaItem != null || state.isLoadingInfo) {
        MediaDetailDialog(
            state = state,
            onPlay = { id, s, e ->
                onPlayMedia(id, s, e)
                onCloseMediaInfo()
            },
            onToggleFav = onToggleFav,
            onDismiss = onCloseMediaInfo
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp)
    ) {
        Spacer(Modifier.height(8.dp))

        // Top Bar: Active Playlist Switcher + 1-tap Return to Primary + Grid/List View Toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val activePl = state.activePlaylist
            val isOnPrimary = activePl == null ||
                state.primaryPlaylistIndex < 0 ||
                activePl.index == state.primaryPlaylistIndex ||
                (state.primaryPlaylistHost.isNotBlank() && activePl.host == state.primaryPlaylistHost)

            Surface(
                modifier = Modifier
                    .weight(1f)
                    .clickable { showPlaylistSheet = true },
                shape = RoundedCornerShape(12.dp),
                color = IpvioColors.Surface,
                border = BorderStroke(1.dp, IpvioColors.Hairline)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlaylistPlay,
                        contentDescription = null,
                        tint = IpvioColors.Accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = activePl?.name ?: if (isAr) "اختر القائمة النشطة" else "Active Playlist",
                        color = IpvioColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = IpvioColors.TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (!isOnPrimary) {
                FilledTonalButton(
                    onClick = onReturnToPrimary,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = IpvioColors.AccentTint,
                        contentColor = IpvioColors.Accent
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isAr) "الأساسية" else "Primary", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            IconButton(
                onClick = {
                    val next = if (state.searchViewMode == SearchViewMode.GRID) SearchViewMode.LIST else SearchViewMode.GRID
                    onToggleViewMode(next)
                }
            ) {
                Icon(
                    imageVector = if (state.searchViewMode == SearchViewMode.GRID) Icons.Rounded.ViewList else Icons.Rounded.GridView,
                    contentDescription = "Toggle View",
                    tint = IpvioColors.Accent
                )
            }

            IconButton(onClick = onRefresh) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = IpvioColors.TextSecondary)
            }
        }

        Spacer(Modifier.height(8.dp))

        // Bilingual voice search (ar-EG / en-US) using Android's built-in RecognizerIntent (zero extra SDKs)
        val voiceLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.StartActivityForResult()
        ) { res ->
            if (res.resultCode == Activity.RESULT_OK) {
                val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
                if (!spoken.isNullOrBlank()) {
                    onQueryChange(spoken)
                }
            }
        }

        // Search input
        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            leadingIcon = {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = IpvioColors.Accent)
            },
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = {
                        runCatching {
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (isAr) "ar-EG" else "en-US")
                                putExtra(RecognizerIntent.EXTRA_PROMPT, if (isAr) "قل اسم القناة أو الفيلم" else "Speak channel or movie name")
                            }
                            voiceLauncher.launch(intent)
                        }
                    }) {
                        Icon(
                            Icons.Rounded.Mic,
                            contentDescription = if (isAr) "بحث صوتي" else "Voice search",
                            tint = IpvioColors.Accent
                        )
                    }
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Rounded.Clear, contentDescription = "Clear", tint = IpvioColors.TextSecondary)
                        }
                    }
                }
            },
            placeholder = {
                Text(
                    text = if (state.searchSection == SearchSection.EPG) {
                        if (isAr) "ابحث في دليل البرامج (EPG)..." else "Search TV guide programs (EPG)..."
                    } else {
                        if (isAr) "ابحث عن قناة، فيلم، أو مسلسل..." else "Search live channels, movies, series..."
                    },
                    fontSize = 13.sp
                )
            }
        )

        Spacer(Modifier.height(8.dp))

        // Section chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SectionChip(if (isAr) "الرئيسية" else "Home", state.searchSection == SearchSection.HOME) {
                onSelectSection(SearchSection.HOME)
            }
            SectionChip(if (isAr) "مباشر" else "Live TV", state.searchSection == SearchSection.LIVE) {
                onSelectSection(SearchSection.LIVE)
            }
            SectionChip(if (isAr) "أفلام" else "Movies", state.searchSection == SearchSection.MOVIES) {
                onSelectSection(SearchSection.MOVIES)
            }
            SectionChip(if (isAr) "مسلسلات" else "Series", state.searchSection == SearchSection.SERIES) {
                onSelectSection(SearchSection.SERIES)
            }
            SectionChip(if (isAr) "دليل EPG" else "EPG Guide", state.searchSection == SearchSection.EPG) {
                onSelectSection(SearchSection.EPG)
            }
            SectionChip(if (isAr) "الرياضة" else "Sports", state.searchSection == SearchSection.SPORT) {
                onSelectSection(SearchSection.SPORT)
            }
        }

        Spacer(Modifier.height(8.dp))

        // Content area
        if (state.searchQuery.trim().length >= 2 && state.searchSection != SearchSection.EPG) {
            GlobalSearchResultsView(
                state = state,
                onItemClick = onOpenMediaInfo,
                onToggleFav = onToggleFav
            )
        } else if (state.selectedCategory != null) {
            CategoryDrillDownView(
                state = state,
                onBack = onCloseCategory,
                onItemClick = onOpenMediaInfo,
                onToggleFav = onToggleFav,
                onLoadMore = onLoadMoreCategory
            )
        } else {
            when (state.searchSection) {
                SearchSection.HOME -> HomeBrowseView(
                    state = state,
                    onResumeClick = { r -> onPlayMedia(r.id, r.season, r.episode) },
                    onItemClick = onOpenMediaInfo,
                    onCategoryClick = onOpenCategory,
                    onWatchSport = onWatchSport
                )
                SearchSection.LIVE -> CategoryListSection(
                    categories = state.liveCategories,
                    emptyText = if (isAr) "لا توجد تصنيفات بث مباشر" else "No live categories loaded",
                    onClick = { onOpenCategory("l", it.group) }
                )
                SearchSection.MOVIES -> CategoryListSection(
                    categories = state.browseCategories,
                    emptyText = if (isAr) "لا توجد تصنيفات أفلام" else "No movie categories loaded",
                    onClick = { onOpenCategory("m", it.group) }
                )
                SearchSection.SERIES -> CategoryListSection(
                    categories = state.browseCategories,
                    emptyText = if (isAr) "لا توجد تصنيفات مسلسلات" else "No series categories loaded",
                    onClick = { onOpenCategory("s", it.group) }
                )
                SearchSection.EPG -> EpgProgramSearchView(
                    state = state,
                    onSetUpcoming = onSetEpgUpcoming,
                    onPlayChannel = { onPlayMedia(it, 0, 0) }
                )
                SearchSection.SPORT -> SportsHubView(
                    state = state,
                    onFilter = onLoadSports,
                    onWatch = onWatchSport,
                    onPin = onPinSport,
                    onSelectLeague = onSelectLeague,
                    onToggleTeamFav = onToggleTeamFav
                )
            }
        }
    }
}

@Composable
private fun SectionChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = IpvioColors.AccentTint,
            selectedLabelColor = IpvioColors.Accent
        )
    )
}

@Composable
private fun HomeBrowseView(
    state: UiState,
    onResumeClick: (ResumeItem) -> Unit,
    onItemClick: (MediaItem) -> Unit,
    onCategoryClick: (kind: String, group: String) -> Unit,
    onWatchSport: (String) -> Unit = {}
) {
    val isAr = state.isAr
    var surprisePick by remember { mutableStateOf<Any?>(null) }

    fun pickRandom(): Any? {
        val pool = buildList<Any> {
            state.sportGames.filter { it.state == 1 && it.watchable }.forEach { add(it) }
            state.resumeItems.forEach { add(it) }
            state.categoryItems.forEach { add(it) }
            state.favoriteChannels.forEach { add(it) }
        }
        return if (pool.isNotEmpty()) pool.random() else null
    }

    surprisePick?.let { pick ->
        val (title, subtitle, posterUrl) = when (pick) {
            is SportGame -> Triple(
                if (pick.home.isNotBlank() && pick.away.isNotBlank()) "${pick.home} vs ${pick.away}" else pick.title,
                if (isAr) "⚽ مباشر الآن • ${pick.league}" else "⚽ LIVE Now • ${pick.league}",
                ""
            )
            is ResumeItem -> Triple(
                pick.title,
                if (pick.season > 0 || pick.episode > 0) "S${pick.season} • E${pick.episode}" else (if (isAr) "متابعة المشاهدة" else "Continue Watching"),
                pick.poster
            )
            is MediaItem -> Triple(
                pick.title,
                buildList {
                    if (pick.year > 0) add(pick.year.toString())
                    if (pick.rating > 0.0) add(String.format("★ %.1f", pick.rating))
                    if (pick.group.isNotBlank()) add(pick.group)
                }.joinToString(" • "),
                pick.poster
            )
            else -> Triple("", "", "")
        }

        AlertDialog(
            onDismissRequest = { surprisePick = null },
            containerColor = IpvioColors.Surface,
            title = {
                Text(
                    text = if (isAr) "🎲 اقتراح عشوائي لك" else "🎲 Surprise Me Pick",
                    color = IpvioColors.TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (posterUrl.isNotBlank()) {
                        PosterThumbnail(
                            url = posterUrl,
                            title = title,
                            modifier = Modifier.size(width = 64.dp, height = 90.dp)
                        )
                    } else {
                        Surface(
                            modifier = Modifier.size(56.dp),
                            shape = RoundedCornerShape(14.dp),
                            color = IpvioColors.AccentTint
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (pick is SportGame) Icons.Rounded.SportsSoccer else Icons.Rounded.Casino,
                                    contentDescription = null,
                                    tint = IpvioColors.Accent,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(title, color = IpvioColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 2)
                        if (subtitle.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(subtitle, color = IpvioColors.AccentSoft, fontSize = 12.sp, maxLines = 2)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        when (pick) {
                            is SportGame -> onWatchSport(pick.key)
                            is ResumeItem -> onResumeClick(pick)
                            is MediaItem -> onItemClick(pick)
                        }
                        surprisePick = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = IpvioColors.Accent,
                        contentColor = IpvioColors.FocusInk
                    )
                ) {
                    Text(if (isAr) "▶ شغّل على التلفزيون" else "▶ Watch on TV", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { surprisePick = pickRandom() }) {
                    Text(if (isAr) "🎲 اقتراح آخر" else "🎲 Pick Another", color = IpvioColors.Accent)
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        val hasPool = state.sportGames.any { it.state == 1 && it.watchable } ||
            state.resumeItems.isNotEmpty() ||
            state.categoryItems.isNotEmpty() ||
            state.favoriteChannels.isNotEmpty()
        if (hasPool) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { surprisePick = pickRandom() },
                    shape = RoundedCornerShape(14.dp),
                    color = IpvioColors.AccentTint,
                    border = BorderStroke(1.dp, IpvioColors.Accent.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Casino, contentDescription = null, tint = IpvioColors.Accent, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = if (isAr) "فاجئني — اقتراح عشوائي" else "Surprise Me",
                                    color = IpvioColors.Accent,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (isAr) "اختيار فيلم أو مباراة مباشرة عشوائياً" else "Pick a random movie or live match",
                                    color = IpvioColors.TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = IpvioColors.Accent)
                    }
                }
            }
        }
        if (state.resumeItems.isNotEmpty()) {
            item {
                Text(
                    text = if (isAr) "متابعة المشاهدة" else "Continue Watching",
                    color = IpvioColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(state.resumeItems, key = { "res_${it.id}_${it.season}_${it.episode}" }) { item ->
                        Surface(
                            modifier = Modifier
                                .width(150.dp)
                                .clickable { onResumeClick(item) },
                            shape = RoundedCornerShape(14.dp),
                            color = IpvioColors.Surface,
                            border = BorderStroke(1.dp, IpvioColors.Hairline)
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                PosterThumbnail(
                                    url = item.poster,
                                    title = item.title,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(92.dp)
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = item.title,
                                    color = IpvioColors.TextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (item.season > 0 || item.episode > 0) {
                                    Text(
                                        text = "S${item.season} • E${item.episode}",
                                        color = IpvioColors.AccentSoft,
                                        fontSize = 10.sp
                                    )
                                }
                                if (item.pct > 0) {
                                    Spacer(Modifier.height(4.dp))
                                    LinearProgressIndicator(
                                        progress = { (item.pct / 100f).coerceIn(0.05f, 1f) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(3.dp)
                                            .clip(CircleShape),
                                        color = IpvioColors.Accent,
                                        trackColor = IpvioColors.SurfaceOverlayStrong
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (state.favoriteChannels.isNotEmpty()) {
            item {
                Text(
                    text = if (isAr) "المفضلة (${state.favoriteChannels.size})" else "Favorites (${state.favoriteChannels.size})",
                    color = IpvioColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(state.favoriteChannels, key = { "fav_${it.id}" }) { ch ->
                        Surface(
                            modifier = Modifier
                                .width(135.dp)
                                .clickable { onItemClick(ch) },
                            shape = RoundedCornerShape(14.dp),
                            color = IpvioColors.Surface,
                            border = BorderStroke(1.dp, IpvioColors.Hairline)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                PosterThumbnail(
                                    url = ch.poster,
                                    title = ch.title,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(74.dp)
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = ch.title,
                                    color = IpvioColors.TextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        if (state.liveCategories.isNotEmpty()) {
            item {
                Text(
                    text = if (isAr) "أقسام البث المباشر" else "Live TV Categories",
                    color = IpvioColors.AccentSoft,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            items(state.liveCategories.take(12), key = { "h_l_${it.group}" }) { cat ->
                CategoryRowCard(cat) { onCategoryClick("l", cat.group) }
            }
        }

        if (state.browseCategories.isNotEmpty()) {
            item {
                Text(
                    text = if (isAr) "أقسام الأفلام" else "Movie Categories",
                    color = IpvioColors.AccentSoft,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            items(state.browseCategories.take(12), key = { "h_m_${it.group}" }) { cat ->
                CategoryRowCard(cat) { onCategoryClick("m", cat.group) }
            }
        }
    }
}

@Composable
private fun CategoryListSection(
    categories: List<CategoryItem>,
    emptyText: String,
    onClick: (CategoryItem) -> Unit
) {
    if (categories.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(emptyText, color = IpvioColors.TextMuted, fontSize = 14.sp)
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(categories, key = { it.group }) { cat ->
            CategoryRowCard(cat) { onClick(cat) }
        }
    }
}

@Composable
private fun CategoryRowCard(cat: CategoryItem, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = IpvioColors.Surface,
        border = BorderStroke(1.dp, IpvioColors.Hairline)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = cat.group,
                color = IpvioColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.mediumWeight(),
                modifier = Modifier.weight(1f)
            )
            if (cat.count > 0) {
                Surface(
                    shape = CircleShape,
                    color = IpvioColors.SurfaceRaised
                ) {
                    Text(
                        text = cat.count.toString(),
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                        color = IpvioColors.Accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

private fun FontWeight.Companion.mediumWeight(): FontWeight = FontWeight.Medium

@Composable
private fun CategoryDrillDownView(
    state: UiState,
    onBack: () -> Unit,
    onItemClick: (MediaItem) -> Unit,
    onToggleFav: (String) -> Unit,
    onLoadMore: () -> Unit
) {
    val isAr = state.isAr
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = null, tint = IpvioColors.Accent)
                Spacer(Modifier.width(4.dp))
                Text(if (isAr) "الأقسام" else "Categories", color = IpvioColors.Accent)
            }
            Text(
                text = state.selectedCategory.orEmpty(),
                color = IpvioColors.TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (state.isLoadingCategory && state.categoryItems.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = IpvioColors.Accent)
            }
            return
        }

        MediaCollectionListOrGrid(
            items = state.categoryItems,
            viewMode = state.searchViewMode,
            hasMore = state.categoryNextCursor != null,
            isLoadingMore = state.isLoadingCategory,
            isAr = isAr,
            onItemClick = onItemClick,
            onToggleFav = onToggleFav,
            onLoadMore = onLoadMore
        )
    }
}

@Composable
private fun GlobalSearchResultsView(
    state: UiState,
    onItemClick: (MediaItem) -> Unit,
    onToggleFav: (String) -> Unit
) {
    val isAr = state.isAr
    val resp = state.searchResponse
    if (state.isSearching && resp.totalCount == 0) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = IpvioColors.Accent)
        }
        return
    }
    val combined = remember(resp) {
        resp.live + resp.movies + resp.series
    }
    if (combined.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = if (isAr) "لا توجد نتائج مطابقة" else "No matching results",
                color = IpvioColors.TextMuted
            )
        }
        return
    }
    MediaCollectionListOrGrid(
        items = combined,
        viewMode = state.searchViewMode,
        hasMore = false,
        isLoadingMore = false,
        isAr = isAr,
        onItemClick = onItemClick,
        onToggleFav = onToggleFav,
        onLoadMore = {}
    )
}

@Composable
private fun MediaCollectionListOrGrid(
    items: List<MediaItem>,
    viewMode: SearchViewMode,
    hasMore: Boolean,
    isLoadingMore: Boolean,
    isAr: Boolean,
    onItemClick: (MediaItem) -> Unit,
    onToggleFav: (String) -> Unit,
    onLoadMore: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (viewMode == SearchViewMode.GRID) {
            val rows = items.chunked(3)
            items(rows.size) { rIdx ->
                val rowItems = rows[rIdx]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    for (col in 0 until 3) {
                        val media = rowItems.getOrNull(col)
                        if (media != null) {
                            MediaPosterCard(
                                item = media,
                                modifier = Modifier.weight(1f),
                                onClick = { onItemClick(media) }
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        } else {
            items(items, key = { "${it.kind}_${it.id}" }) { media ->
                MediaRowItem(
                    item = media,
                    isAr = isAr,
                    onClick = { onItemClick(media) },
                    onToggleFav = { onToggleFav(media.id) }
                )
            }
        }

        if (hasMore) {
            item {
                OutlinedButton(
                    onClick = onLoadMore,
                    enabled = !isLoadingMore,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (isAr) "تحميل المزيد" else "Load More", color = IpvioColors.Accent)
                }
            }
        }
    }
}

@Composable
private fun MediaPosterCard(
    item: MediaItem,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = IpvioColors.Surface,
        border = BorderStroke(1.dp, IpvioColors.Hairline)
    ) {
        Column(modifier = Modifier.padding(7.dp)) {
            Box {
                PosterThumbnail(
                    url = item.poster,
                    title = item.title,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(0.68f)
                )
                if (item.rating > 0.0) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(5.dp),
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xCC000000)
                    ) {
                        Text(
                            text = String.format("★ %.1f", item.rating),
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                            color = IpvioColors.KeyYellow,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = item.title,
                color = IpvioColors.TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (item.year > 0 || item.quality.isNotBlank()) {
                Text(
                    text = listOfNotNull(
                        item.year.takeIf { it > 0 }?.toString(),
                        item.quality.takeIf { it.isNotBlank() }
                    ).joinToString(" • "),
                    color = IpvioColors.TextMuted,
                    fontSize = 10.sp,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun MediaRowItem(
    item: MediaItem,
    isAr: Boolean,
    onClick: () -> Unit,
    onToggleFav: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = IpvioColors.Surface,
        border = BorderStroke(1.dp, IpvioColors.Hairline)
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PosterThumbnail(
                url = item.poster,
                title = item.title,
                modifier = Modifier.size(width = 56.dp, height = 74.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    color = IpvioColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = buildList {
                    val kindLabel = when (item.kind) {
                        "l" -> if (isAr) "مباشر" else "Live"
                        "s" -> if (isAr) "مسلسل" else "Series"
                        else -> if (isAr) "فيلم" else "Movie"
                    }
                    add(kindLabel)
                    if (item.year > 0) add(item.year.toString())
                    if (item.rating > 0) add(String.format("★ %.1f", item.rating))
                    if (item.group.isNotBlank()) add(item.group)
                }.joinToString(" • ")
                Text(text = meta, color = IpvioColors.TextSecondary, fontSize = 11.sp, maxLines = 1)
                if (item.nowPlaying.isNotBlank()) {
                    Text(
                        text = item.nowPlaying,
                        color = IpvioColors.AccentSoft,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(onClick = onToggleFav) {
                Icon(
                    imageVector = if (item.fav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    contentDescription = "Fav",
                    tint = if (item.fav) IpvioColors.KeyYellow else IpvioColors.TextMuted
                )
            }
        }
    }
}

@Composable
private fun EpgProgramSearchView(
    state: UiState,
    onSetUpcoming: (Boolean) -> Unit,
    onPlayChannel: (String) -> Unit
) {
    val isAr = state.isAr
    val fmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = !state.epgUpcoming,
                onClick = { onSetUpcoming(false) },
                label = { Text(if (isAr) "يعرض الآن" else "On Now") }
            )
            FilterChip(
                selected = state.epgUpcoming,
                onClick = { onSetUpcoming(true) },
                label = { Text(if (isAr) "البرامج القادمة" else "Upcoming") }
            )
        }
        Spacer(Modifier.height(8.dp))

        if (state.searchQuery.trim().length < 2) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = if (isAr) "اكتب اسم البرنامج أو الفيلم في شريط البحث بالأعلى" else "Type a program title above to search EPG",
                    color = IpvioColors.TextMuted,
                    fontSize = 13.sp
                )
            }
            return
        }

        if (state.isSearching) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = IpvioColors.Accent)
            }
            return
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(state.progHits, key = { "${it.id}_${it.startSec}" }) { hit ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPlayChannel(hit.id) },
                    shape = RoundedCornerShape(14.dp),
                    color = IpvioColors.Surface,
                    border = BorderStroke(1.dp, IpvioColors.Hairline)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = hit.title,
                                color = IpvioColors.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = hit.channel,
                                color = IpvioColors.AccentSoft,
                                fontSize = 12.sp
                            )
                            if (hit.startSec > 0) {
                                val tRange = "${fmt.format(Date(hit.startSec * 1000))} – ${fmt.format(Date(hit.endSec * 1000))}"
                                Text(text = tRange, color = IpvioColors.TextMuted, fontSize = 11.sp)
                            }
                        }
                        FilledTonalButton(onClick = { onPlayChannel(hit.id) }) {
                            Text(if (isAr) "مشاهدة" else "Watch")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SportsHubView(
    state: UiState,
    onFilter: (String) -> Unit,
    onWatch: (String) -> Unit,
    onPin: (String) -> Unit,
    onSelectLeague: (String) -> Unit,
    onToggleTeamFav: (String) -> Unit
) {
    val isAr = state.isAr
    var showTeamsTab by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "today" to (if (isAr) "اليوم" else "Today"),
                "live" to (if (isAr) "مباشر الآن" else "Live"),
                "fav" to (if (isAr) "المفضلة" else "Favorites"),
                "mine" to (if (isAr) "المثبّتة" else "Pinned")
            ).forEach { (key, label) ->
                FilterChip(
                    selected = !showTeamsTab && state.sportFilter == key,
                    onClick = {
                        showTeamsTab = false
                        onFilter(key)
                    },
                    label = { Text(label) }
                )
            }
            FilterChip(
                selected = showTeamsTab,
                onClick = { showTeamsTab = true },
                label = { Text(if (isAr) "★ اختيار الفرق" else "★ Pick Teams") }
            )
        }

        Spacer(Modifier.height(8.dp))

        if (showTeamsTab) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(state.sportLeagues, key = { it.path }) { lg ->
                            FilterChip(
                                selected = state.selectedLeaguePath == lg.path,
                                onClick = { onSelectLeague(lg.path) },
                                label = { Text(lg.name) }
                            )
                        }
                    }
                }
                items(state.sportTeams, key = { it.id }) { team ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleTeamFav(team.id) },
                        shape = RoundedCornerShape(12.dp),
                        color = IpvioColors.Surface,
                        border = BorderStroke(1.dp, if (team.fav) IpvioColors.Accent else IpvioColors.Hairline)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(team.name, color = IpvioColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                            Icon(
                                imageVector = if (team.fav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                contentDescription = null,
                                tint = if (team.fav) IpvioColors.KeyYellow else IpvioColors.TextMuted
                            )
                        }
                    }
                }
            }
            return
        }

        if (state.isLoadingSports) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = IpvioColors.Accent)
            }
            return
        }

        if (state.sportGames.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = if (isAr) "لا توجد مباريات في هذا الفلتر حالياً" else "No matches right now",
                    color = IpvioColors.TextMuted
                )
            }
            return
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(state.sportGames, key = { it.key }) { g ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = IpvioColors.Surface,
                    border = BorderStroke(
                        1.dp,
                        if (g.state == 1) IpvioColors.Accent.copy(alpha = 0.6f) else IpvioColors.Hairline
                    )
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = g.league.ifBlank { g.title },
                                color = IpvioColors.AccentSoft,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = g.detail.ifBlank { if (g.state == 1) "LIVE" else "" },
                                color = if (g.state == 1) IpvioColors.Accent else IpvioColors.TextMuted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (g.home.isNotBlank() && g.away.isNotBlank()) {
                                val score = if (g.homeScore.isNotBlank() || g.awayScore.isNotBlank())
                                    "  ${g.homeScore} - ${g.awayScore}  " else "  vs  "
                                "${g.home}$score${g.away}"
                            } else g.title,
                            color = IpvioColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { onPin(g.key) }) {
                                Icon(
                                    imageVector = Icons.Rounded.PushPin,
                                    contentDescription = "Pin",
                                    tint = if (g.pinned) IpvioColors.Accent else IpvioColors.TextMuted
                                )
                            }
                            FilledTonalButton(
                                onClick = { onWatch(g.key) },
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = IpvioColors.AccentTint,
                                    contentColor = IpvioColors.Accent
                                )
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isAr) "تشغيل القناة" else "Watch", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivePlaylistPickerDialog(
    playlists: List<PlaylistItem>,
    primaryIndex: Int,
    primaryHost: String,
    isAr: Boolean,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = IpvioColors.Surface,
        title = {
            Text(
                text = if (isAr) "اختر القائمة النشطة الآن" else "Switch Active Playlist",
                color = IpvioColors.TextPrimary,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(playlists, key = { it.index }) { pl ->
                    val isPrimary = pl.index == primaryIndex ||
                        (primaryHost.isNotBlank() && pl.host == primaryHost)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(pl.index) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (pl.active) IpvioColors.AccentTint else IpvioColors.SurfaceRaised,
                        border = BorderStroke(1.dp, if (pl.active) IpvioColors.Accent else IpvioColors.Hairline)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = (if (isPrimary) "★ " else "") + pl.name,
                                    color = IpvioColors.TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                if (pl.host.isNotBlank()) {
                                    Text(pl.host, color = IpvioColors.TextMuted, fontSize = 11.sp)
                                }
                            }
                            if (pl.active) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = IpvioColors.Accent)
                            }
                        }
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

@Composable
private fun MediaDetailDialog(
    state: UiState,
    onPlay: (id: String, season: Int, episode: Int) -> Unit,
    onToggleFav: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val isAr = state.isAr
    val info = state.selectedInfo
    val item = state.selectedMediaItem
    val seasons = remember(state.seriesEpisodes) {
        state.seriesEpisodes.map { it.season }.distinct().sorted()
    }
    var selectedSeason by remember(seasons) { mutableIntStateOf(seasons.firstOrNull() ?: 1) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 620.dp),
            shape = RoundedCornerShape(24.dp),
            color = IpvioColors.Surface,
            border = BorderStroke(1.dp, IpvioColors.Hairline)
        ) {
            if (state.isLoadingInfo && info == null) {
                Box(modifier = Modifier.padding(48.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = IpvioColors.Accent)
                }
            } else {
                val title = info?.title?.ifBlank { item?.title.orEmpty() } ?: item?.title.orEmpty()
                val poster = info?.poster?.ifBlank { item?.poster.orEmpty() } ?: item?.poster.orEmpty()
                val mediaId = info?.id?.ifBlank { item?.id.orEmpty() } ?: item?.id.orEmpty()

                LazyColumn(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Row(verticalAlignment = Alignment.Top) {
                            PosterThumbnail(
                                url = poster,
                                title = title,
                                modifier = Modifier.size(width = 96.dp, height = 138.dp)
                            )
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    color = IpvioColors.TextPrimary,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(6.dp))
                                val badges = buildList {
                                    if ((info?.year ?: 0) > 0) add(info!!.year.toString())
                                    if ((info?.rating ?: 0.0) > 0.0) add(String.format("★ %.1f", info!!.rating))
                                    if ((info?.runtime ?: 0) > 0) add("${info!!.runtime} min")
                                }.joinToString(" • ")
                                if (badges.isNotEmpty()) {
                                    Text(badges, color = IpvioColors.AccentSoft, fontSize = 12.sp)
                                }
                                if (!info?.genres.isNullOrEmpty()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = info!!.genres.joinToString("، "),
                                        color = IpvioColors.TextSecondary,
                                        fontSize = 12.sp
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            val firstEp = state.seriesEpisodes.firstOrNull()
                                            if (firstEp != null) onPlay(mediaId, firstEp.season, firstEp.episode)
                                            else onPlay(mediaId, info?.season ?: 0, info?.episode ?: 0)
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = IpvioColors.Accent,
                                            contentColor = IpvioColors.FocusInk
                                        ),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (isAr) "تشغيل على TV" else "Play on TV", fontWeight = FontWeight.Bold)
                                    }
                                    IconButton(onClick = { onToggleFav(mediaId) }) {
                                        Icon(
                                            imageVector = if (item?.fav == true) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                            contentDescription = "Fav",
                                            tint = IpvioColors.KeyYellow
                                        )
                                    }
                                }
                                if (title.isNotBlank()) {
                                    val detailCtx = androidx.compose.ui.platform.LocalContext.current
                                    val yearStr = if ((info?.year ?: 0) > 0) " ${info!!.year}" else ""
                                    Spacer(Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        FilledTonalButton(
                                            onClick = {
                                                runCatching {
                                                    val q = java.net.URLEncoder.encode("$title$yearStr trailer", "UTF-8")
                                                    detailCtx.startActivity(
                                                        Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.youtube.com/results?search_query=$q"))
                                                    )
                                                }
                                            },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                            modifier = Modifier.height(30.dp),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Icon(Icons.Rounded.SmartDisplay, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(if (isAr) "تريلر" else "Trailer", fontSize = 11.sp)
                                        }
                                        FilledTonalButton(
                                            onClick = {
                                                runCatching {
                                                    val q = java.net.URLEncoder.encode("$title$yearStr", "UTF-8")
                                                    detailCtx.startActivity(
                                                        Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.imdb.com/find/?q=$q"))
                                                    )
                                                }
                                            },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                            modifier = Modifier.height(30.dp),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(13.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("IMDb", fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (!info?.overview.isNullOrBlank()) {
                        item {
                            Text(
                                text = info!!.overview,
                                color = IpvioColors.TextSecondary,
                                fontSize = 13.sp,
                                lineHeight = 19.sp
                            )
                        }
                    }

                    if (seasons.isNotEmpty()) {
                        item {
                            Text(
                                text = if (isAr) "المواسم والحلقات" else "Seasons & Episodes",
                                color = IpvioColors.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Spacer(Modifier.height(6.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(seasons) { s ->
                                    FilterChip(
                                        selected = selectedSeason == s,
                                        onClick = { selectedSeason = s },
                                        label = { Text(if (isAr) "موسم $s" else "Season $s") }
                                    )
                                }
                            }
                        }
                        val epsForSeason = state.seriesEpisodes.filter { it.season == selectedSeason }
                        items(epsForSeason, key = { "ep_${it.season}_${it.episode}" }) { ep ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onPlay(mediaId, ep.season, ep.episode) },
                                shape = RoundedCornerShape(12.dp),
                                color = IpvioColors.SurfaceRaised,
                                border = BorderStroke(1.dp, IpvioColors.Hairline)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${ep.episode}. ${ep.title}",
                                        color = IpvioColors.TextPrimary,
                                        fontSize = 13.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(Icons.Rounded.PlayCircle, contentDescription = null, tint = IpvioColors.Accent)
                                }
                            }
                        }
                    }

                    item {
                        TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                            Text(if (isAr) "إغلاق" else "Close", color = IpvioColors.TextSecondary)
                        }
                    }
                }
            }
        }
    }
}

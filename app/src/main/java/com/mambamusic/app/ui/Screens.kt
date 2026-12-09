package com.mambamusic.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DownloadForOffline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.mambamusic.app.R
import com.mambamusic.app.data.Manada
import com.mambamusic.app.data.Manadas
import com.mambamusic.app.data.MusicRepo
import com.mambamusic.app.data.Settings as AppPrefs
import com.mambamusic.app.data.Song
import com.mambamusic.app.data.formatDuration
import com.mambamusic.app.data.Library
import com.mambamusic.app.playback.Downloads
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

private enum class Tab { HOME, SEARCH, LIBRARY }

private const val TOP_QUERY = "top hits latino 2026"

// ======================================================================
// Raíz
// ======================================================================

@Composable
fun MambaRoot(conn: PlayerConnection) {
    val p = LocalPalette.current
    val settings by AppPrefs.state.collectAsState()
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    // "manada:<key>", "liked", "recents", "top" o null
    var detail by rememberSaveable { mutableStateOf<String?>(null) }
    var showPlayer by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(conn.isPlaying) {
        while (true) {
            conn.tick()
            delay(500)
        }
    }
    LaunchedEffect(settings.autoUpdate) {
        if (settings.autoUpdate) UpdateUi.checkOnOpen()
    }

    BackHandler(enabled = showPlayer || showSettings || detail != null) {
        when {
            showPlayer -> showPlayer = false
            showSettings -> showSettings = false
            else -> detail = null
        }
    }

    val openSettings = { showSettings = true }

    Box(Modifier.fillMaxSize().background(p.bg)) {
        Box(Modifier.fillMaxSize()) {
            val d = detail
            if (d != null) {
                DetailScreen(d, conn) { detail = null }
            } else when (tab) {
                Tab.HOME -> HomeScreen(conn, openSettings) { detail = it }
                Tab.SEARCH -> SearchScreen(conn, openSettings) { detail = it }
                Tab.LIBRARY -> LibraryScreen(openSettings) { detail = it }
            }
        }

        // Mini reproductor + barra de abajo, flotando sobre el contenido como en Spotify.
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
            if (conn.current != null) MiniPlayer(conn) { showPlayer = true }
            BottomBar(tab) { tab = it; detail = null }
        }

        AnimatedVisibility(
            visible = showSettings,
            enter = slideInHorizontally { it },
            exit = slideOutHorizontally { it },
        ) { SettingsScreen { showSettings = false } }

        AnimatedVisibility(
            visible = showPlayer && conn.current != null,
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
        ) { FullPlayer(conn) { showPlayer = false } }

        if (UpdateUi.showPrompt) UpdatePrompt()
        PlaylistDialogs()
        Toast()
    }
}

/** Espacio al final de las listas para que el mini reproductor no tape nada. */
private val BottomSpace = 150.dp

@Composable
private fun BottomBar(tab: Tab, onTab: (Tab) -> Unit) {
    val p = LocalPalette.current
    val t = LocalTxt.current
    Row(
        Modifier.fillMaxWidth()
            .background(Brush.verticalGradient(listOf(p.bg.copy(alpha = 0.85f), p.bg)))
            .navigationBarsPadding()
            .padding(top = 6.dp, bottom = 4.dp),
    ) {
        BarItem(tab == Tab.HOME, Icons.Filled.Home, Icons.Outlined.Home, t.home) { onTab(Tab.HOME) }
        BarItem(tab == Tab.SEARCH, Icons.Filled.Search, Icons.Outlined.Search, t.search) { onTab(Tab.SEARCH) }
        BarItem(tab == Tab.LIBRARY, Icons.Filled.LibraryMusic, Icons.Outlined.LibraryMusic, t.library) {
            onTab(Tab.LIBRARY)
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.BarItem(
    selected: Boolean, on: ImageVector, off: ImageVector, label: String, onClick: () -> Unit,
) {
    val p = LocalPalette.current
    val color = if (selected) p.text else p.muted
    Column(
        Modifier.weight(1f).clickable(onClick = onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(if (selected) on else off, contentDescription = label, tint = color, modifier = Modifier.size(26.dp))
        Text(label, color = color, fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
    }
}

// ======================================================================
// Inicio
// ======================================================================

@Composable
private fun HomeScreen(conn: PlayerConnection, onSettings: () -> Unit, onOpen: (String) -> Unit) {
    val p = LocalPalette.current
    val t = LocalTxt.current
    val recents by MusicRepo.recents.collectAsState()
    val favs by MusicRepo.favorites.collectAsState()
    val mixes by Library.mixes.collectAsState()
    val playlists by Library.playlists.collectAsState()
    var top by remember { mutableStateOf<List<Song>>(emptyList()) }
    LaunchedEffect(Unit) {
        top = withContext(Dispatchers.IO) { runCatching { MusicRepo.search(TOP_QUERY) }.getOrDefault(emptyList()) }
    }
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val greeting = when (hour) {
        in 5..11 -> t.morning
        in 12..18 -> t.afternoon
        else -> t.night
    }

    LazyColumn(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(0f to p.accent.copy(alpha = 0.22f), 0.25f to p.bg)
        ),
        contentPadding = PaddingValues(bottom = BottomSpace),
    ) {
        item {
            Row(
                Modifier.statusBarsPadding().padding(start = 16.dp, end = 8.dp, top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LogoBadge(34.dp)
                Spacer(Modifier.width(12.dp))
                Text(greeting, fontSize = 24.sp, fontWeight = FontWeight.Black, color = p.text, modifier = Modifier.weight(1f))
                IconButton(onClick = onSettings) {
                    Icon(Icons.Filled.Settings, contentDescription = t.settings, tint = p.text)
                }
            }
        }

        // Accesos rápidos 2 x 4, como Spotify.
        item {
            val tiles = buildList<@Composable () -> Unit> {
                add { QuickTile(t.liked, onClick = { onOpen("liked") }) { LikedCover(56.dp) } }
                add { QuickTile(t.recents, onClick = { onOpen("recents") }) { EmojiCover("🐾", p.accent, 56.dp) } }
                recents.take(4).forEachIndexed { i, s ->
                    add { QuickTile(s.title, onClick = { conn.playList(recents, i, t.recents) }) { Thumb(s.thumb, 56.dp, 0.dp) } }
                }
                Manadas.genres.take(8 - size).forEach { m ->
                    add { QuickTile("${m.genre}", onClick = { onOpen("manada:${m.key}") }) { EmojiCover(m.emoji, Color(m.color), 56.dp) } }
                }
            }
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                tiles.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { tile -> Box(Modifier.weight(1f)) { tile() } }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        if (mixes.isNotEmpty()) {
            item { ShelfTitle("✨ ${t.mixes}") }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(mixes) { m ->
                        Column(Modifier.width(150.dp).clickable { onOpen("mix:${m.key}") }) {
                            Box(Modifier.clip(RoundedCornerShape(6.dp))) { MixCover(m, 150.dp) }
                            Text(m.subtitle, fontSize = 13.sp, color = p.muted, maxLines = 2,
                                modifier = Modifier.padding(top = 8.dp))
                        }
                    }
                }
            }
        }
        if (playlists.isNotEmpty()) {
            item { ShelfTitle("📃 ${t.playlists}") }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(playlists) { pl ->
                        Column(Modifier.width(150.dp).clickable { onOpen("playlist:${pl.id}") }) {
                            Box(Modifier.clip(RoundedCornerShape(6.dp))) { PlaylistCover(pl, 150.dp) }
                            Text(pl.name, fontSize = 14.sp, color = p.text, fontWeight = FontWeight.Bold, maxLines = 1,
                                modifier = Modifier.padding(top = 8.dp))
                        }
                    }
                }
            }
        }

        if (top.isNotEmpty()) {
            item { ShelfTitle(t.topHits) }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    itemsIndexed(top.take(15)) { i, s -> SongCard(s) { conn.playList(top, i, t.topHits) } }
                }
            }
        }

        listOf(t.manadas to Manadas.genres, "✝️ ${t.christian}" to Manadas.christian).forEach { (title, list) ->
            item { ShelfTitle(title) }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(list) { m ->
                        Column(Modifier.width(150.dp).clickable { onOpen("manada:${m.key}") }) {
                            ManadaCover(m, 150.dp)
                            Text(m.desc, fontSize = 13.sp, color = p.muted, maxLines = 1,
                                modifier = Modifier.padding(top = 8.dp))
                        }
                    }
                }
            }
        }

        if (recents.isNotEmpty()) {
            item { ShelfTitle(t.recents) }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    itemsIndexed(recents.take(20)) { i, s -> SongCard(s) { conn.playList(recents, i, t.recents) } }
                }
            }
        }

        if (favs.isNotEmpty()) {
            item { ShelfTitle(t.liked) }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    itemsIndexed(favs.take(20)) { i, s -> SongCard(s) { conn.playList(favs, i, t.liked) } }
                }
            }
        }
    }
}

@Composable
private fun ShelfTitle(text: String) {
    Text(
        text, fontSize = 22.sp, fontWeight = FontWeight.Black, color = LocalPalette.current.text,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 12.dp),
    )
}

@Composable
private fun QuickTile(title: String, onClick: () -> Unit, cover: @Composable () -> Unit) {
    val p = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(6.dp))
            .background(p.elevated.copy(alpha = if (p.dark) 0.9f else 1f))
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        cover()
        Text(
            title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = p.text, maxLines = 2,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 10.dp),
        )
    }
}

@Composable
private fun SongCard(s: Song, onClick: () -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.width(150.dp).clickable(onClick = onClick)) {
        Thumb(s.thumb, 150.dp, 6.dp)
        Text(s.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold,
            color = p.text, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
        Text(s.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, color = p.muted, fontSize = 13.sp)
    }
}

// ======================================================================
// Portadas
// ======================================================================

@Composable
fun LogoBadge(size: Dp) {
    Box(Modifier.size(size).clip(CircleShape)) {
        Image(painterResource(R.drawable.ic_launcher_background), null, Modifier.fillMaxSize())
        Image(painterResource(R.drawable.ic_launcher_foreground), "MambaMusic", Modifier.fillMaxSize().scale(1.4f))
    }
}

@Composable
private fun Thumb(url: String, size: Dp, corner: Dp) {
    AsyncImage(
        model = url, contentDescription = null, contentScale = ContentScale.Crop,
        modifier = Modifier.size(size).clip(RoundedCornerShape(corner)).background(LocalPalette.current.card),
    )
}

@Composable
private fun LikedCover(size: Dp) {
    Box(
        Modifier.size(size).background(Brush.linearGradient(listOf(Color(0xFF450AF5), Color(0xFF8E8EE5), Color(0xFFC4EFD9)))),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Favorite, null, tint = Color.White, modifier = Modifier.size(size * 0.42f))
    }
}

@Composable
private fun EmojiCover(emoji: String, color: Color, size: Dp) {
    Box(
        Modifier.size(size).background(Brush.linearGradient(listOf(color, lerp(color, Color.Black, 0.55f)))),
        contentAlignment = Alignment.Center,
    ) { Text(emoji, fontSize = (size.value * 0.45f).sp) }
}

@Composable
private fun ManadaCover(m: Manada, size: Dp) {
    val c = Color(m.color)
    Box(
        Modifier.size(size).clip(RoundedCornerShape(6.dp))
            .background(Brush.linearGradient(listOf(c, lerp(c, Color.Black, 0.6f)))),
    ) {
        Text(
            m.emoji, fontSize = (size.value * 0.42f).sp,
            modifier = Modifier.align(Alignment.BottomEnd).offset(x = size * 0.06f, y = size * 0.04f).rotate(18f),
        )
        Text(
            m.genre, color = Color.White, fontWeight = FontWeight.Black, fontSize = (size.value * 0.11f).sp,
            lineHeight = (size.value * 0.12f).sp, modifier = Modifier.padding(size * 0.08f),
        )
    }
}

// ======================================================================
// Buscar
// ======================================================================

@Composable
private fun SearchScreen(conn: PlayerConnection, onSettings: () -> Unit, onOpen: (String) -> Unit) {
    val p = LocalPalette.current
    val t = LocalTxt.current
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Song>?>(emptyList()) }
    var failed by remember { mutableStateOf(false) }
    var searched by rememberSaveable { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var suggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    var typing by remember { mutableStateOf(false) }
    var session by remember { mutableStateOf<MusicRepo.SongSearch?>(null) }
    var artists by remember { mutableStateOf<List<MusicRepo.Artist>>(emptyList()) }
    var albums by remember { mutableStateOf<List<MusicRepo.Album>>(emptyList()) }
    var tab by rememberSaveable { mutableStateOf(0) } // 0 todo, 1 canciones, 2 álbumes, 3 artistas
    var loadingMore by remember { mutableStateOf(false) }

    fun search() {
        val q = query.trim()
        if (q.isEmpty()) return
        focus.clearFocus()
        typing = false
        results = null
        artists = emptyList()
        albums = emptyList()
        searched = q
        val ss = MusicRepo.SongSearch(q)
        session = ss
        scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { ss.more() } }
            if (session === ss) {
                results = r.getOrNull() ?: emptyList()
                failed = r.isFailure
            }
        }
        scope.launch {
            val a = withContext(Dispatchers.IO) { runCatching { MusicRepo.searchArtists(q) }.getOrDefault(emptyList()) }
            if (session === ss) artists = a
        }
        scope.launch {
            val al = withContext(Dispatchers.IO) { runCatching { MusicRepo.searchAlbums(q) }.getOrDefault(emptyList()) }
            if (session === ss) albums = al
        }
    }

    /** Trae más canciones cuando llegas al final de la lista. */
    fun loadMore() {
        val ss = session ?: return
        if (loadingMore || !ss.hasMore || results == null) return
        loadingMore = true
        scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { ss.more() } }
            if (session === ss) r.getOrNull()?.let { results = it }
            loadingMore = false
        }
    }
    LaunchedEffect(Unit) { if (searched.isNotEmpty() && results?.isEmpty() == true) { query = searched; search() } }

    // Sugerencias de YouTube Music mientras escribes.
    LaunchedEffect(query) {
        if (!typing || query.isBlank()) { suggestions = emptyList(); return@LaunchedEffect }
        delay(300)
        suggestions = withContext(Dispatchers.IO) {
            runCatching { com.mambamusic.app.data.InnerTube.suggestions(query) }.getOrDefault(emptyList())
        }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            LogoBadge(34.dp)
            Spacer(Modifier.width(12.dp))
            Text(t.search, fontSize = 24.sp, fontWeight = FontWeight.Black, color = p.text, modifier = Modifier.weight(1f))
            IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, t.settings, tint = p.text) }
        }
        val boxBg = if (p.dark) Color.White else p.card
        Row(
            Modifier.padding(16.dp).fillMaxWidth().height(48.dp).clip(RoundedCornerShape(8.dp)).background(boxBg)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Search, null, tint = Color(0xFF121212), modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(10.dp))
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) Text(t.searchHint, color = Color(0xFF535353), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                BasicTextField(
                    value = query,
                    onValueChange = { query = it; typing = true },
                    singleLine = true,
                    textStyle = TextStyle(color = Color(0xFF121212), fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                    cursorBrush = SolidColor(Color(0xFF121212)),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { search() }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotEmpty()) {
                IconButton(onClick = { query = ""; results = emptyList(); searched = "" }) {
                    Icon(Icons.Filled.Close, null, tint = Color(0xFF121212))
                }
            }
        }

        if (typing && suggestions.isNotEmpty()) {
            LazyColumn(contentPadding = PaddingValues(bottom = BottomSpace)) {
                items(suggestions) { sug ->
                    Row(
                        Modifier.fillMaxWidth().clickable { query = sug; typing = false; suggestions = emptyList(); search() }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.Search, null, tint = p.muted, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(16.dp))
                        Text(sug, color = p.text, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        } else if (searched.isEmpty()) {
            // Explorar todo: las manadas como las tarjetas de géneros de Spotify.
            LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = BottomSpace)) {
                listOf(t.browseAll to Manadas.genres, "✝️ ${t.christian}" to Manadas.christian).forEach { (title, list) ->
                    item {
                        Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = p.text,
                            modifier = Modifier.padding(top = 8.dp, bottom = 10.dp))
                    }
                    items(list.chunked(2)) { row ->
                        Row(Modifier.padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            row.forEach { m ->
                                BrowseCard(m, Modifier.weight(1f)) { onOpen("manada:${m.key}") }
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        } else {
            val list = results
            Row(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip(t.all, tab == 0) { tab = 0 }
                Chip(t.songsTab, tab == 1) { tab = 1 }
                Chip(t.albumsTab, tab == 2) { tab = 2 }
                Chip(t.artistsTab, tab == 3) { tab = 3 }
            }
            LazyColumn(contentPadding = PaddingValues(bottom = BottomSpace)) {
                if (tab == 2) {
                    if (albums.isEmpty()) item { Loading() }
                    items(albums) { a ->
                        LibraryRow(a.name, listOf(t.album, a.artist, a.year).filter { it.isNotBlank() }.joinToString(" · "),
                            onClick = { onOpen("album:${a.url}") }) { Thumb(a.thumb, 64.dp, 0.dp) }
                    }
                    return@LazyColumn
                }
                if (tab == 3) {
                    if (artists.isEmpty()) item { Loading() }
                    items(artists) { a ->
                        LibraryRow(a.name, t.artistsTab.dropLast(1), onClick = { onOpen("artist:${a.name}") }) {
                            AsyncImage(model = a.thumb, contentDescription = null, contentScale = ContentScale.Crop,
                                modifier = Modifier.size(64.dp).clip(CircleShape).background(p.card))
                        }
                    }
                    return@LazyColumn
                }
                if (tab == 0 && albums.isNotEmpty()) {
                    item { ShelfTitle(t.albumsTab) }
                    item {
                        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            items(albums) { a ->
                                Column(Modifier.width(140.dp).clickable { onOpen("album:${a.url}") }) {
                                    Thumb(a.thumb, 140.dp, 6.dp)
                                    Text(a.name, color = p.text, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                                        overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
                                    Text(listOf(a.year, a.artist).filter { it.isNotBlank() }.joinToString(" · "),
                                        color = p.muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
                if (tab == 0 && artists.isNotEmpty()) {
                    item { ShelfTitle(t.artistsTab) }

                    item {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            modifier = Modifier.padding(bottom = 8.dp),
                        ) {
                            items(artists) { a ->
                                Column(
                                    Modifier.width(96.dp).clickable { onOpen("artist:${a.name}") },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    AsyncImage(
                                        model = a.thumb, contentDescription = null, contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(96.dp).clip(CircleShape).background(p.card),
                                    )
                                    Text(a.name, color = p.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                                }
                            }
                        }
                    }
                }
                if (tab == 0) item { ShelfTitle(t.songsTab) }
                songItems(list, failed, conn, t.nothingFound, searched)
                if (!list.isNullOrEmpty() && session?.hasMore == true) {
                    item(key = "mas-${list.size}") {
                        LaunchedEffect(list.size) { loadMore() }
                        Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = p.accent, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BrowseCard(m: Manada, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(100.dp).clip(RoundedCornerShape(8.dp)).background(Color(m.color)).clickable(onClick = onClick),
    ) {
        Text(
            m.genre, color = Color.White, fontWeight = FontWeight.Black, fontSize = 17.sp,
            modifier = Modifier.padding(12.dp).width(110.dp),
        )
        Text(
            m.emoji, fontSize = 52.sp,
            modifier = Modifier.align(Alignment.BottomEnd).offset(x = 10.dp, y = 8.dp).rotate(25f),
        )
    }
}

// ======================================================================
// Tu guarida (biblioteca)
// ======================================================================

@Composable
private fun LibraryScreen(onSettings: () -> Unit, onOpen: (String) -> Unit) {
    val p = LocalPalette.current
    val t = LocalTxt.current
    val favs by MusicRepo.favorites.collectAsState()
    val recents by MusicRepo.recents.collectAsState()
    val playlists by Library.playlists.collectAsState()
    val downloads by Downloads.done.collectAsState()
    var filter by rememberSaveable { mutableStateOf(0) } // 0 todo, 1 manadas

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            LogoBadge(34.dp)
            Spacer(Modifier.width(12.dp))
            Text(t.library, fontSize = 24.sp, fontWeight = FontWeight.Black, color = p.text, modifier = Modifier.weight(1f))
            IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, t.settings, tint = p.text) }
        }
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip(t.all, filter == 0) { filter = 0 }
            Chip(t.manadas, filter == 1) { filter = 1 }
            Chip("✝️ ${t.christian}", filter == 2) { filter = 2 }
        }
        LazyColumn(contentPadding = PaddingValues(bottom = BottomSpace)) {
            if (filter == 0) {
                item {
                    LibraryRow(t.createPlaylist, t.newPlaylist, onClick = { PlaylistUi.naming = null to emptyList() }) {
                        Box(Modifier.size(64.dp).background(p.card), contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Add, null, tint = p.text, modifier = Modifier.size(30.dp))
                        }
                    }
                }
                item {
                    LibraryRow(t.liked, "🐍 ${favs.size} ${t.songs}", onClick = { onOpen("liked") }) { LikedCover(64.dp) }
                }
                item {
                    LibraryRow(t.downloads, "${downloads.size} ${t.songs} · ${t.downloadsDesc}", onClick = { onOpen("downloads") }) {
                        EmojiCover("📥", Color(0xFF1E8C5A), 64.dp)
                    }
                }
                items(playlists) { pl ->
                    LibraryRow(pl.name, "${t.playlists.dropLast(1)} · ${pl.songs.size} ${t.songs}", onClick = { onOpen("playlist:${pl.id}") }) {
                        PlaylistCover(pl, 64.dp)
                    }
                }
                item {
                    LibraryRow(t.recents, "${recents.size} ${t.songs}", onClick = { onOpen("recents") }) {
                        EmojiCover("🐾", p.accent, 64.dp)
                    }
                }
            }
            val shown = when (filter) {
                1 -> Manadas.genres
                2 -> Manadas.christian
                else -> Manadas.genres + Manadas.christian
            }
            items(shown) { m ->
                LibraryRow(m.genre, m.desc, onClick = { onOpen("manada:${m.key}") }) {
                    EmojiCover(m.emoji, Color(m.color), 64.dp)
                }
            }
        }
    }
}

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(
        Modifier.clip(CircleShape).background(if (selected) p.accent else p.card).clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
    ) { Text(text, color = if (selected) p.onAccent else p.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
private fun LibraryRow(title: String, subtitle: String, onClick: () -> Unit, cover: @Composable () -> Unit) {
    val p = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.clip(RoundedCornerShape(4.dp))) { cover() }
        Column(Modifier.padding(start = 12.dp)) {
            Text(title, color = p.text, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, maxLines = 1)
            Text(subtitle, color = p.muted, fontSize = 13.sp, maxLines = 1)
        }
    }
}

// ======================================================================
// Lista (manada, favoritos, huellas, lo más sonado)
// ======================================================================

@Composable
private fun DetailScreen(id: String, conn: PlayerConnection, onBack: () -> Unit) {
    val p = LocalPalette.current
    val t = LocalTxt.current
    val favs by MusicRepo.favorites.collectAsState()
    val recents by MusicRepo.recents.collectAsState()
    val manada = if (id.startsWith("manada:")) Manadas.byKey(id.removePrefix("manada:")) else null
    val artist = if (id.startsWith("artist:")) id.removePrefix("artist:") else null
    val albumUrl = if (id.startsWith("album:")) id.removePrefix("album:") else null
    var albumInfo by remember(id) { mutableStateOf(albumUrl?.let { MusicRepo.album(it) }) }
    val playlistId = if (id.startsWith("playlist:")) id.removePrefix("playlist:") else null
    val mixKey = if (id.startsWith("mix:")) id.removePrefix("mix:") else null
    val mix = mixKey?.let { Library.mix(it) }
    val playlists by Library.playlists.collectAsState()
    val playlist = playlistId?.let { pid -> playlists.firstOrNull { it.id == pid } }
    val downloadsDone by Downloads.done.collectAsState()
    val downloading by Downloads.progress.collectAsState()
    var plMenu by remember { mutableStateOf(false) }

    var loaded by remember(id) { mutableStateOf<List<Song>?>(null) }
    var failed by remember(id) { mutableStateOf(false) }
    LaunchedEffect(id) {
        if (manada != null || artist != null || albumUrl != null || mixKey != null || id == "top") {
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    when {
                        manada != null -> MusicRepo.manada(manada.key)
                        artist != null -> MusicRepo.artistSongs(artist)
                        albumUrl != null -> MusicRepo.albumSongs(albumUrl).also { albumInfo = MusicRepo.album(albumUrl) }
                        mixKey != null -> Library.mixSongs(mixKey)
                        else -> MusicRepo.search(TOP_QUERY)
                    }
                }
            }
            loaded = r.getOrNull() ?: emptyList()
            failed = r.isFailure
        }
    }
    val songs: List<Song>? = when {
        id == "liked" -> favs
        id == "recents" -> recents
        id == "downloads" -> downloadsDone
        playlistId != null -> playlist?.songs ?: emptyList()
        else -> loaded
    }
    val title = when {
        playlistId != null -> playlist?.name ?: t.playlists
        mix != null -> mix.title
        id == "downloads" -> t.downloads
        albumUrl != null -> albumInfo?.name ?: t.album
        artist != null -> artist
        manada != null -> manada.genre
        id == "liked" -> t.liked
        id == "recents" -> t.recents
        else -> t.topHits
    }
    val color = when {
        manada != null -> Color(manada.color)
        mix != null -> Color(mix.color)
        id == "liked" -> Color(0xFF5038A0)
        id == "downloads" -> Color(0xFF1E8C5A)
        else -> p.accent
    }

    LazyColumn(
        Modifier.fillMaxSize().background(Brush.verticalGradient(0f to lerp(color, p.bg, 0.35f), 0.45f to p.bg)),
        contentPadding = PaddingValues(bottom = BottomSpace),
    ) {
        item {
            Column(Modifier.statusBarsPadding().padding(horizontal = 8.dp, vertical = 4.dp)) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = p.text) }
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(220.dp).clip(if (artist != null) CircleShape else RoundedCornerShape(6.dp))) {
                        when {
                            playlist != null -> PlaylistCover(playlist, 220.dp)
                            mix != null -> MixCover(mix, 220.dp)
                            id == "downloads" -> EmojiCover("📥", color, 220.dp)
                            albumUrl != null -> Thumb(albumInfo?.thumb ?: "", 220.dp, 0.dp)
                            artist != null -> AsyncImage(
                                model = MusicRepo.artistThumb(artist), contentDescription = null,
                                contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().background(p.card),
                            )
                            manada != null -> ManadaCover(manada, 220.dp)
                            id == "liked" -> LikedCover(220.dp)
                            id == "recents" -> EmojiCover("🐾", color, 220.dp)
                            else -> EmojiCover("🌴", color, 220.dp)
                        }
                    }
                }
                Text(title, fontSize = 26.sp, fontWeight = FontWeight.Black, color = p.text,
                    modifier = Modifier.padding(start = 8.dp, top = 20.dp))
                Row(Modifier.padding(start = 8.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    LogoBadge(20.dp)
                    Text(
                        "  MambaMusic" + (songs?.let { " · ${it.size} ${t.songs}" } ?: "") +
                            (manada?.let { " · ${it.emoji} ${it.desc}" } ?: "") +
                            (albumInfo?.let { a -> listOf(a.artist, a.year).filter { it.isNotBlank() }.joinToString(" · ", prefix = " · ") } ?: ""),
                        color = p.muted, fontSize = 13.sp,
                    )
                }
                val list = songs
                Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    // Descargar todo
                    if (!list.isNullOrEmpty() && id != "downloads") {
                        val all = list.all { s -> downloadsDone.any { it.id == s.id } }
                        val busy = list.any { downloading.containsKey(it.id) }
                        IconButton(onClick = { if (!all) Downloads.download(list) }) {
                            when {
                                all -> Icon(Icons.Filled.DownloadDone, t.downloadAll, tint = p.accent, modifier = Modifier.size(28.dp))
                                busy -> CircularProgressIndicator(color = p.accent, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                                else -> Icon(Icons.Filled.DownloadForOffline, t.downloadAll, tint = p.muted, modifier = Modifier.size(28.dp))
                            }
                        }
                    }
                    // Guardar en una playlist
                    if (!list.isNullOrEmpty() && playlistId == null) {
                        IconButton(onClick = { PlaylistUi.adding = list }) {
                            Icon(Icons.AutoMirrored.Filled.PlaylistAdd, t.addToPlaylist, tint = p.muted, modifier = Modifier.size(28.dp))
                        }
                    }
                    if (playlist != null) {
                        Box {
                            IconButton(onClick = { plMenu = true }) { Icon(Icons.Filled.MoreVert, null, tint = p.muted) }
                            DropdownMenu(expanded = plMenu, onDismissRequest = { plMenu = false }) {
                                DropdownMenuItem(text = { Text(t.rename) }, onClick = {
                                    PlaylistUi.naming = playlist.id to emptyList(); plMenu = false
                                })
                                DropdownMenuItem(text = { Text(t.delete) }, onClick = {
                                    Library.delete(playlist.id); plMenu = false; onBack()
                                })
                            }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { if (!list.isNullOrEmpty()) conn.playList(list.shuffled(), 0, title) }) {
                        Icon(Icons.Filled.Shuffle, null, tint = p.accent, modifier = Modifier.size(28.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(
                        Modifier.size(56.dp).clip(CircleShape).background(p.accent)
                            .clickable { if (!list.isNullOrEmpty()) conn.playList(list, 0, title) },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Filled.PlayArrow, null, tint = p.onAccent, modifier = Modifier.size(34.dp)) }
                }
            }
        }
        songItems(
            songs, failed, conn,
            when {
                id == "liked" -> t.emptyLiked
                id == "recents" -> t.emptyRecents
                id == "downloads" -> t.emptyDownloads
                playlistId != null -> t.emptyPlaylist
                else -> t.nothingFound
            },
            title, playlistId,
        )
    }
}

// ======================================================================
// Canciones
// ======================================================================

@Composable
private fun SongList(songs: List<Song>?, failed: Boolean, conn: PlayerConnection, emptyText: String, from: String) {
    LazyColumn(contentPadding = PaddingValues(bottom = BottomSpace)) {
        songItems(songs, failed, conn, emptyText, from)
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.songItems(
    songs: List<Song>?, failed: Boolean, conn: PlayerConnection, emptyText: String, from: String,
    playlistId: String? = null,
) {
    when {
        songs == null -> item { Loading() }
        failed -> item { Empty("🦖", null) }
        songs.isEmpty() -> item { Empty("🦗", emptyText) }
        else -> itemsIndexed(songs, key = { _, s -> s.id }) { i, s ->
            SongRow(s, conn, playlistId) { conn.playList(songs, i, from) }
        }
    }
}

@Composable
private fun Loading() {
    val p = LocalPalette.current
    Column(Modifier.fillMaxWidth().padding(48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator(color = p.accent)
        Text(LocalTxt.current.hunting + " 🐾", color = p.muted, modifier = Modifier.padding(top = 12.dp))
    }
}

@Composable
private fun Empty(emoji: String, text: String?) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxWidth().padding(40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(emoji, fontSize = 52.sp)
        Text(text ?: LocalTxt.current.noConnection, color = p.muted, textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 12.dp))
    }
}

@Composable
private fun SongRow(s: Song, conn: PlayerConnection, playlistId: String? = null, onClick: () -> Unit) {
    val p = LocalPalette.current
    val t = LocalTxt.current
    val favs by MusicRepo.favorites.collectAsState()
    val favorite = favs.any { it.id == s.id }
    val playing = conn.current?.id == s.id
    var menu by remember { mutableStateOf(false) }
    val done by Downloads.done.collectAsState()
    val progress by Downloads.progress.collectAsState()
    val downloaded = done.any { it.id == s.id }
    val downloading = progress[s.id]
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Thumb(s.thumb, 50.dp, 4.dp)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(s.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 16.sp,
                color = if (playing) p.accent else p.text)
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (downloaded) {
                    Icon(Icons.Filled.DownloadForOffline, null, tint = p.accent, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                } else if (downloading != null) {
                    CircularProgressIndicator(progress = { downloading }, color = p.accent, strokeWidth = 2.dp,
                        modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(5.dp))
                }
                if (favorite) {
                    Icon(Icons.Filled.Favorite, null, tint = p.accent, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(4.dp))
                }
                val sub = listOf(s.artist, formatDuration(s.durationSec)).filter { it.isNotBlank() }.joinToString(" · ")
                Text(sub, maxLines = 1, overflow = TextOverflow.Ellipsis, color = p.muted, fontSize = 13.sp)
            }
        }
        Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, null, tint = p.muted) }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text(if (favorite) "💔 ${t.liked}" else "❤ ${t.liked}") },
                    onClick = { MusicRepo.toggleFavorite(s); menu = false },
                )
                DropdownMenuItem(
                    text = { Text(t.playNext) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.QueueMusic, null) },
                    onClick = { conn.playNext(s); menu = false },
                )
                DropdownMenuItem(
                    text = { Text(t.addToPlaylist) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, null) },
                    onClick = { PlaylistUi.adding = listOf(s); menu = false },
                )
                DropdownMenuItem(
                    text = { Text(if (downloaded) t.removeDownload else t.download) },
                    leadingIcon = { Icon(if (downloaded) Icons.Filled.DeleteOutline else Icons.Filled.Download, null) },
                    onClick = { if (downloaded) Downloads.remove(s) else Downloads.download(listOf(s)); menu = false },
                )
                if (playlistId != null) {
                    DropdownMenuItem(
                        text = { Text(t.removeFromPlaylist) },
                        leadingIcon = { Icon(Icons.Filled.RemoveCircleOutline, null) },
                        onClick = { com.mambamusic.app.data.Library.remove(playlistId, s.id); menu = false },
                    )
                }
            }
        }
    }
}

// ======================================================================
// Reproductor
// ======================================================================

@Composable
private fun MiniPlayer(conn: PlayerConnection, onOpen: () -> Unit) {
    val p = LocalPalette.current
    val t = LocalTxt.current
    val s = conn.current ?: return
    val favs by MusicRepo.favorites.collectAsState()
    val favorite = favs.any { it.id == s.id }
    val settings by AppPrefs.state.collectAsState()
    val art = rememberArtColor(s.thumb, p.accent, settings.artColors)
    val bg = if (p.dark) lerp(art, Color.Black, 0.62f) else lerp(art, Color.White, 0.7f)
    val progress = if (conn.duration > 0) (conn.position.toFloat() / conn.duration).coerceIn(0f, 1f) else 0f
    Column(
        Modifier.padding(horizontal = 8.dp).fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(bg)
            .clickable(onClick = onOpen),
    ) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Thumb(s.thumb, 40.dp, 4.dp)
            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                Text(s.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold,
                    fontSize = 14.sp, color = p.text)
                Text(if (conn.failed) t.songError else s.artist, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    fontSize = 13.sp, color = p.muted)
            }
            IconButton(onClick = { MusicRepo.toggleFavorite(s) }) {
                Icon(if (favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, null,
                    tint = if (favorite) p.accent else p.text)
            }
            if (conn.isBuffering) {
                Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = p.text, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                }
            } else {
                IconButton(onClick = { conn.toggle() }) {
                    Icon(if (conn.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, null, tint = p.text,
                        modifier = Modifier.size(30.dp))
                }
            }
        }
        Box(Modifier.padding(horizontal = 8.dp).fillMaxWidth().height(2.dp).clip(CircleShape).background(p.text.copy(alpha = 0.2f))) {
            Box(Modifier.fillMaxWidth(progress).height(2.dp).background(p.text))
        }
        Spacer(Modifier.height(2.dp))
    }
}

@Composable
private fun FullPlayer(conn: PlayerConnection, onClose: () -> Unit) {
    // El reproductor siempre va oscuro y con letras blancas para que resalten los colores.
    val p = LocalPalette.current.copy(
        dark = true, text = Color.White, muted = Color.White.copy(alpha = 0.72f),
        bg = Color(0xFF0B0B0F), card = Color(0xFF2A2A30), surface = Color(0xFF16161C),
    )
    val t = LocalTxt.current
    val s = conn.current ?: return
    val settings by AppPrefs.state.collectAsState()
    val favs by MusicRepo.favorites.collectAsState()
    val favorite = favs.any { it.id == s.id }
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }
    var panel by rememberSaveable { mutableStateOf(0) } // 0 carátula, 1 letra, 2 cola
    var menu by remember { mutableStateOf(false) }

    // La carátula "respira" mientras suena, como una mamba al acecho.
    val breathe = rememberInfiniteTransition(label = "respira")
    val scale by breathe.animateFloat(
        initialValue = 1f,
        targetValue = if (conn.isPlaying) 1.025f else 1f,
        animationSpec = infiniteRepeatable(tween(1500), RepeatMode.Reverse),
        label = "escala",
    )
    val art = rememberArtColor(s.thumb, p.accent, settings.artColors)
    val colors = rememberArtColors(s.thumb, p.accent, settings.artColors)
    val glow by breathe.animateFloat(
        initialValue = 0.35f,
        targetValue = if (conn.isPlaying) 0.9f else 0.35f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "brillo",
    )

    androidx.compose.runtime.CompositionLocalProvider(LocalPalette provides p) {
    AnimatedColorBackground(colors, conn.isPlaying, p.bg) {
    Column(
        Modifier.fillMaxSize()
            .clickable(enabled = false) {}
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.KeyboardArrowDown, null, tint = p.text, modifier = Modifier.size(32.dp))
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(t.playingFrom, color = p.text.copy(alpha = 0.8f), fontSize = 11.sp, letterSpacing = 1.sp)
                Text(conn.source, color = p.text, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, null, tint = p.text) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    Text("🌙 ${t.sleepTimer}", fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                    listOf(15, 30, 45, 60, 90).forEach { m ->
                        DropdownMenuItem(text = { Text("$m ${t.minutes}") }, onClick = { conn.setSleep(m); menu = false })
                    }
                    DropdownMenuItem(text = { Text(t.endOfSong) }, onClick = { conn.setSleep(-1); menu = false })
                    if (conn.sleepAt != 0L) {
                        DropdownMenuItem(text = { Text(t.sleepOff) }, onClick = { conn.setSleep(0); menu = false })
                    }
                }
            }
        }
        if (conn.sleepAt != 0L) {
            val left = if (conn.sleepAt > 0) "${((conn.sleepAt - System.currentTimeMillis()) / 60_000 + 1)} ${t.minutes}" else t.endOfSong.lowercase()
            Text("🌙 ${t.sleepLeft} $left", color = p.text.copy(alpha = 0.85f), fontSize = 12.sp,
                modifier = Modifier.padding(top = 2.dp))
        }

        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            when (panel) {
                1 -> LyricsView(s, conn, art)
                2 -> QueueView(conn)
                else -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    AsyncImage(
                        model = s.thumb, contentDescription = null, contentScale = ContentScale.Crop,
                        modifier = Modifier.weight(1f, fill = false).aspectRatio(1f).scale(scale)
                            .shadow(32.dp, RoundedCornerShape(14.dp), ambientColor = colors[0].copy(alpha = glow), spotColor = colors[1 % colors.size].copy(alpha = glow))
                            .clip(RoundedCornerShape(14.dp))
                            .border(2.dp, Brush.linearGradient(colors), RoundedCornerShape(14.dp))
                            .background(p.card),
                    )
                    ColorEqualizer(
                        colors, conn.isPlaying,
                        Modifier.fillMaxWidth().height(64.dp).padding(top = 14.dp),
                    )
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (panel != 0) {
                Thumb(s.thumb, 48.dp, 4.dp)
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(s.title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = p.text, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
                Text(if (conn.failed) t.songError else s.artist, fontSize = 16.sp, color = p.muted, maxLines = 1)
            }
            IconButton(onClick = { MusicRepo.toggleFavorite(s) }) {
                Icon(if (favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, null,
                    tint = if (favorite) p.accent else p.text, modifier = Modifier.size(28.dp))
            }
        }

        val duration = conn.duration.coerceAtLeast(1)
        GradientSeekBar(
            progress = conn.position.toFloat() / duration,
            colors = colors,
            track = Color.White.copy(alpha = 0.18f),
            modifier = Modifier.fillMaxWidth().height(28.dp).padding(top = 6.dp),
        ) { f -> conn.seekTo((f * duration).toLong()) }
        Row(Modifier.fillMaxWidth()) {
            Text(formatDuration(conn.position / 1000).ifEmpty { "0:00" }, color = p.muted, fontSize = 12.sp)
            Spacer(Modifier.weight(1f))
            Text(formatDuration(conn.duration / 1000), color = p.muted, fontSize = 12.sp)
        }
        Row(
            Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { conn.toggleShuffle() }) {
                Icon(Icons.Filled.Shuffle, null, tint = if (conn.shuffle) p.accent else p.text)
            }
            IconButton(onClick = { conn.previous() }, modifier = Modifier.size(56.dp)) {
                Icon(Icons.Filled.SkipPrevious, null, tint = p.text, modifier = Modifier.size(42.dp))
            }
            Box(
                Modifier.size(72.dp).scale(if (conn.isPlaying) 0.96f + glow * 0.06f else 1f)
                    .shadow(20.dp, CircleShape, ambientColor = colors[0], spotColor = colors[0])
                    .clip(CircleShape).background(Brush.linearGradient(colors.take(3)))
                    .clickable { conn.toggle() },
                contentAlignment = Alignment.Center,
            ) {
                if (conn.isBuffering) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 3.dp, modifier = Modifier.size(30.dp))
                } else {
                    Icon(if (conn.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, null,
                        tint = Color.White, modifier = Modifier.size(40.dp))
                }
            }
            IconButton(onClick = { conn.next() }, modifier = Modifier.size(56.dp)) {
                Icon(Icons.Filled.SkipNext, null, tint = p.text, modifier = Modifier.size(42.dp))
            }
            IconButton(onClick = { conn.cycleRepeat() }) {
                Icon(
                    if (conn.repeatMode == androidx.media3.common.Player.REPEAT_MODE_ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                    null,
                    tint = if (conn.repeatMode != androidx.media3.common.Player.REPEAT_MODE_OFF) p.accent else p.text,
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            PanelTab("📝 ${t.lyrics}", panel == 1) { panel = if (panel == 1) 0 else 1 }
            PanelTab("🐾 ${t.queue}", panel == 2) { panel = if (panel == 2) 0 else 2 }
        }
    }
    }
    }
}

@Composable
private fun PanelTab(text: String, selected: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(
        Modifier.clip(CircleShape).background(if (selected) p.text.copy(alpha = 0.18f) else Color.Transparent)
            .clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 8.dp),
    ) { Text(text, color = p.text, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, fontSize = 14.sp) }
}

@Composable
private fun LyricsView(song: Song, conn: PlayerConnection, art: Color) {
    val p = LocalPalette.current
    val t = LocalTxt.current
    var lines by remember(song.id) { mutableStateOf<List<com.mambamusic.app.data.LyricLine>?>(null) }
    LaunchedEffect(song.id) {
        lines = withContext(Dispatchers.IO) { runCatching { com.mambamusic.app.data.Lyrics.get(song) }.getOrDefault(emptyList()) }
    }
    val list = lines
    when {
        list == null -> CircularProgressIndicator(color = p.text)
        list.isEmpty() -> Text(t.noLyrics, color = p.muted, textAlign = TextAlign.Center)
        else -> {
            val synced = list.first().timeMs >= 0
            val current = if (synced) list.indexOfLast { it.timeMs <= conn.position + 300 }.coerceAtLeast(0) else -1
            val state = androidx.compose.foundation.lazy.rememberLazyListState()
            LaunchedEffect(current) {
                if (current >= 0) state.animateScrollToItem((current - 2).coerceAtLeast(0))
            }
            LazyColumn(
                state = state,
                modifier = Modifier.fillMaxSize().padding(vertical = 12.dp).clip(RoundedCornerShape(12.dp))
                    .background(lerp(art, Color.Black, 0.35f).copy(alpha = 0.55f)).padding(horizontal = 18.dp),
                contentPadding = PaddingValues(vertical = 24.dp),
            ) {
                itemsIndexed(list) { i, line ->
                    val active = i == current
                    val passed = synced && i < current
                    Text(
                        line.text.ifBlank { "♪" },
                        color = when {
                            !synced -> Color.White
                            active -> Color.White
                            passed -> Color.White.copy(alpha = 0.55f)
                            else -> Color.Black.copy(alpha = 0.55f)
                        },
                        fontSize = if (active) 24.sp else 21.sp,
                        fontWeight = FontWeight.Black,
                        lineHeight = 28.sp,
                        modifier = Modifier.fillMaxWidth()
                            .clickable(enabled = synced) { conn.seekTo(line.timeMs) }
                            .padding(vertical = 7.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun QueueView(conn: PlayerConnection) {
    val p = LocalPalette.current
    val queue = conn.queue
    val state = androidx.compose.foundation.lazy.rememberLazyListState(conn.queueIndex.coerceAtLeast(0))
    LazyColumn(state = state, modifier = Modifier.fillMaxSize().padding(vertical = 12.dp)) {
        itemsIndexed(queue) { i, s ->
            val now = i == conn.queueIndex
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                    .background(if (now) p.text.copy(alpha = 0.12f) else Color.Transparent)
                    .clickable { conn.playAt(i) }.padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Thumb(s.thumb, 44.dp, 4.dp)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(s.title, color = if (now) p.accent else p.text, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.SemiBold)
                    Text(s.artist, color = p.muted, fontSize = 13.sp, maxLines = 1)
                }
                if (now) Text("🐍", fontSize = 18.sp)
            }
        }
    }
}

// ======================================================================
// Aviso de actualización al abrir
// ======================================================================

@Composable
private fun UpdatePrompt() {
    val t = LocalTxt.current
    val p = LocalPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val status = UpdateUi.status
    val info = when (status) {
        is UpdateStatus.Available -> status.info
        is UpdateStatus.Downloading -> status.info
        is UpdateStatus.Ready -> status.info
        else -> null
    }
    if (info == null) {
        LaunchedEffect(Unit) { UpdateUi.showPrompt = false }
        return
    }
    AlertDialog(
        onDismissRequest = { UpdateUi.showPrompt = false },
        containerColor = p.surface,
        icon = { LogoBadge(48.dp) },
        title = { Text("${t.newVersion} ${info.versionName}", color = p.text) },
        text = {
            if (status is UpdateStatus.Downloading) {
                Column {
                    Text(t.downloading, color = p.muted)
                    LinearProgressIndicator(
                        progress = { status.progress }, color = p.accent,
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    )
                }
            } else Text(t.autoCheckDesc, color = p.muted)
        },
        confirmButton = {
            TextButton(
                enabled = status !is UpdateStatus.Downloading,
                onClick = { scope.launch { UpdateUi.downloadAndInstall(context, info) } },
            ) { Text(t.install, color = p.accent, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = { UpdateUi.showPrompt = false }) { Text(t.later, color = p.muted) }
        },
    )
}

package com.mambamusic.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.mambamusic.app.R
import com.mambamusic.app.data.Manada
import com.mambamusic.app.data.Manadas
import com.mambamusic.app.data.MusicRepo
import com.mambamusic.app.data.Song
import com.mambamusic.app.data.formatDuration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

private enum class Tab(val label: String, val emoji: String) {
    SELVA("Selva", "🌴"), CAZAR("Cazar", "🔎"), GUARIDA("Guarida", "🐍")
}

@Composable
fun MambaRoot(conn: PlayerConnection) {
    var tab by rememberSaveable { mutableStateOf(Tab.SELVA) }
    var manadaKey by rememberSaveable { mutableStateOf<String?>(null) }
    var showPlayer by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(conn.isPlaying) {
        while (true) {
            conn.tick()
            delay(500)
        }
    }

    BackHandler(enabled = showPlayer || manadaKey != null) {
        if (showPlayer) showPlayer = false else manadaKey = null
    }

    Box(Modifier.fillMaxSize().background(Mamba.Black)) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) {
                val key = manadaKey
                if (key != null) {
                    ManadaScreen(Manadas.byKey(key)!!, conn) { manadaKey = null }
                } else when (tab) {
                    Tab.SELVA -> SelvaScreen(conn) { manadaKey = it.key }
                    Tab.CAZAR -> CazarScreen(conn)
                    Tab.GUARIDA -> GuaridaScreen(conn)
                }
            }
            if (conn.current != null) MiniPlayer(conn) { showPlayer = true }
            NavigationBar(containerColor = Mamba.Surface) {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t && manadaKey == null,
                        onClick = { tab = t; manadaKey = null },
                        icon = { Text(t.emoji, fontSize = 20.sp) },
                        label = { Text(t.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedTextColor = Mamba.Green,
                            indicatorColor = Mamba.Green.copy(alpha = 0.18f),
                            unselectedTextColor = Mamba.Muted,
                        ),
                    )
                }
            }
        }
        AnimatedVisibility(
            visible = showPlayer && conn.current != null,
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
        ) {
            FullPlayer(conn) { showPlayer = false }
        }
    }
}

// ---------------- Selva (inicio) ----------------

@Composable
private fun SelvaScreen(conn: PlayerConnection, onManada: (Manada) -> Unit) {
    val recents by MusicRepo.recents.collectAsState()
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(2) }) { Header() }
        if (recents.isNotEmpty()) {
            item(span = { GridItemSpan(2) }) { SectionTitle("🐾 Huellas recientes") }
            item(span = { GridItemSpan(2) }) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    itemsIndexed(recents.take(20)) { i, s ->
                        SongCard(s) { conn.playList(recents, i) }
                    }
                }
            }
        }
        item(span = { GridItemSpan(2) }) { SectionTitle("🦁 Manadas") }
        items(Manadas.all) { m -> ManadaCard(m) { onManada(m) } }
    }
}

@Composable
private fun Header() {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val greeting = when (hour) {
        in 5..11 -> "Buenos días, la selva despierta"
        in 12..18 -> "Buenas tardes, a cazar canciones"
        else -> "Buenas noches, hora de los búhos"
    }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 4.dp)) {
        Box(Modifier.size(52.dp).clip(RoundedCornerShape(14.dp))) {
            Image(
                painter = painterResource(R.drawable.ic_launcher_background),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
            )
            Image(
                painter = painterResource(R.drawable.ic_launcher_foreground),
                contentDescription = "MambaMusic",
                modifier = Modifier.fillMaxSize().scale(1.35f),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(
                "MambaMusic",
                fontSize = 26.sp,
                fontWeight = FontWeight.Black,
                color = Mamba.Green,
            )
            Text(greeting, color = Mamba.Muted, fontSize = 14.sp)
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        fontSize = 19.sp,
        fontWeight = FontWeight.Bold,
        color = Mamba.Text,
        modifier = Modifier.padding(top = 8.dp),
    )
}

@Composable
private fun ManadaCard(m: Manada, onClick: () -> Unit) {
    val c = Color(m.color)
    Box(
        Modifier
            .fillMaxWidth()
            .height(104.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(listOf(c.copy(alpha = 0.85f), c.copy(alpha = 0.25f), Mamba.Card)))
            .clickable(onClick = onClick)
            .padding(14.dp),
    ) {
        Text(
            m.emoji,
            fontSize = 44.sp,
            modifier = Modifier.align(Alignment.BottomEnd),
        )
        Column(Modifier.align(Alignment.TopStart)) {
            Text(m.genre, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White, maxLines = 2)
            Text(m.animal, fontSize = 12.sp, color = Color.White.copy(alpha = 0.75f))
        }
    }
}

@Composable
private fun SongCard(s: Song, onClick: () -> Unit) {
    Column(Modifier.width(132.dp).clickable(onClick = onClick)) {
        AsyncImage(
            model = s.thumb,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(132.dp).clip(RoundedCornerShape(14.dp)).background(Mamba.Card),
        )
        Text(s.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 6.dp))
        Text(s.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Mamba.Muted, fontSize = 12.sp)
    }
}

// ---------------- Manada (género) ----------------

@Composable
private fun ManadaScreen(m: Manada, conn: PlayerConnection, onBack: () -> Unit) {
    var songs by remember(m.key) { mutableStateOf<List<Song>?>(null) }
    var failed by remember(m.key) { mutableStateOf(false) }
    LaunchedEffect(m.key) {
        val r = withContext(Dispatchers.IO) { runCatching { MusicRepo.manada(m.key) } }
        songs = r.getOrNull() ?: emptyList()
        failed = r.isFailure
    }
    val c = Color(m.color)
    Column(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxWidth()
                .background(Brush.verticalGradient(listOf(c.copy(alpha = 0.6f), Mamba.Black)))
                .statusBarsPadding()
                .padding(16.dp)
        ) {
            Column {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Atrás")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(m.emoji, fontSize = 56.sp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Manada del ${m.animal}", color = Color.White.copy(alpha = 0.8f))
                        Text(m.genre, fontSize = 28.sp, fontWeight = FontWeight.Black)
                    }
                }
                val list = songs
                if (!list.isNullOrEmpty()) {
                    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PillButton("▶  Tocar", Mamba.Green, Mamba.Black) { conn.playList(list, 0) }
                        PillButton("🔀  Al azar", Mamba.Card, Mamba.Text) {
                            conn.playList(list.shuffled(), 0)
                        }
                    }
                }
            }
        }
        SongList(songs, failed, conn, emptyText = "No encontramos canciones en esta manada")
    }
}

@Composable
private fun PillButton(text: String, bg: Color, fg: Color, onClick: () -> Unit) {
    Box(
        Modifier.clip(CircleShape).background(bg).clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp)
    ) { Text(text, color = fg, fontWeight = FontWeight.Bold) }
}

// ---------------- Cazar (buscar) ----------------

@Composable
private fun CazarScreen(conn: PlayerConnection) {
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Song>?>(emptyList()) }
    var failed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current

    fun search() {
        if (query.isBlank()) return
        focus.clearFocus()
        results = null
        scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { MusicRepo.search(query) } }
            results = r.getOrNull() ?: emptyList()
            failed = r.isFailure
        }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Text(
            "Cazar canciones",
            fontSize = 26.sp, fontWeight = FontWeight.Black, color = Mamba.Green,
            modifier = Modifier.padding(start = 16.dp, top = 16.dp),
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Canción, artista o álbum…") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { search() }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Mamba.Green,
                unfocusedBorderColor = Mamba.Card,
                focusedContainerColor = Mamba.Surface,
                unfocusedContainerColor = Mamba.Surface,
            ),
            modifier = Modifier.fillMaxWidth().padding(16.dp),
        )
        if (results?.isEmpty() == true && !failed && query.isBlank()) {
            EmptyState("🐍", "Escribe lo que quieras escuchar.\nLa mamba lo caza en YouTube Music.")
        } else {
            SongList(results, failed, conn, emptyText = "Nada por aquí. Prueba otra búsqueda")
        }
    }
}

// ---------------- Guarida (biblioteca) ----------------

@Composable
private fun GuaridaScreen(conn: PlayerConnection) {
    val favs by MusicRepo.favorites.collectAsState()
    val recents by MusicRepo.recents.collectAsState()
    var showRecents by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Text(
            "Tu guarida",
            fontSize = 26.sp, fontWeight = FontWeight.Black, color = Mamba.Green,
            modifier = Modifier.padding(start = 16.dp, top = 16.dp),
        )
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton(
                "❤  Favoritos (${favs.size})",
                if (!showRecents) Mamba.Green else Mamba.Card,
                if (!showRecents) Mamba.Black else Mamba.Text,
            ) { showRecents = false }
            PillButton(
                "🐾  Huellas",
                if (showRecents) Mamba.Green else Mamba.Card,
                if (showRecents) Mamba.Black else Mamba.Text,
            ) { showRecents = true }
        }
        val list = if (showRecents) recents else favs
        if (list.isEmpty()) {
            EmptyState(
                if (showRecents) "🐾" else "🥚",
                if (showRecents) "Todavía no hay huellas.\nToca algo y aparecerá aquí."
                else "Tu guarida está vacía.\nToca el ❤ en cualquier canción para guardarla.",
            )
        } else {
            SongList(list, false, conn, emptyText = "")
        }
    }
}

// ---------------- Listas ----------------

@Composable
private fun SongList(songs: List<Song>?, failed: Boolean, conn: PlayerConnection, emptyText: String) {
    when {
        songs == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = Mamba.Green)
                Text("Cazando… 🐾", color = Mamba.Muted, modifier = Modifier.padding(top = 12.dp))
            }
        }
        failed -> EmptyState("🦖", "No hubo conexión con la selva.\nRevisa tu internet e intenta otra vez.")
        songs.isEmpty() -> EmptyState("🦗", emptyText)
        else -> {
            val favs by MusicRepo.favorites.collectAsState()
            LazyColumn(contentPadding = PaddingValues(bottom = 12.dp)) {
                itemsIndexed(songs, key = { _, s -> s.id }) { i, s ->
                    SongRow(
                        s,
                        playing = conn.current?.id == s.id,
                        favorite = favs.any { it.id == s.id },
                        onClick = { conn.playList(songs, i) },
                        onFavorite = { MusicRepo.toggleFavorite(s) },
                        onQueue = { conn.playNext(s) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SongRow(
    s: Song,
    playing: Boolean,
    favorite: Boolean,
    onClick: () -> Unit,
    onFavorite: () -> Unit,
    onQueue: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            AsyncImage(
                model = s.thumb,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(54.dp).clip(RoundedCornerShape(10.dp)).background(Mamba.Card),
            )
            if (playing) {
                Box(
                    Modifier.size(54.dp).clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center,
                ) { Text("🐍", fontSize = 22.sp) }
            }
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                s.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                fontWeight = FontWeight.SemiBold,
                color = if (playing) Mamba.Green else Mamba.Text,
            )
            val sub = listOf(s.artist, formatDuration(s.durationSec)).filter { it.isNotBlank() }.joinToString(" · ")
            Text(sub, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Mamba.Muted, fontSize = 13.sp)
        }
        IconButton(onClick = onQueue) {
            Icon(Icons.Default.QueueMusic, contentDescription = "Tocar después", tint = Mamba.Muted)
        }
        IconButton(onClick = onFavorite) {
            Icon(
                if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                contentDescription = "Guarida",
                tint = if (favorite) Mamba.Green else Mamba.Muted,
            )
        }
    }
}

@Composable
private fun EmptyState(emoji: String, text: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(emoji, fontSize = 56.sp)
            Text(
                text, color = Mamba.Muted, fontSize = 15.sp,
                modifier = Modifier.padding(top = 12.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

// ---------------- Reproductor ----------------

@Composable
private fun MiniPlayer(conn: PlayerConnection, onOpen: () -> Unit) {
    val s = conn.current ?: return
    val progress = if (conn.duration > 0) conn.position.toFloat() / conn.duration else 0f
    Column(Modifier.fillMaxWidth().background(Mamba.Surface).clickable(onClick = onOpen)) {
        Box(Modifier.fillMaxWidth().height(2.dp).background(Mamba.Card)) {
            Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).height(2.dp).background(Mamba.Green))
        }
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = s.thumb, contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)).background(Mamba.Card),
            )
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(s.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                Text(
                    conn.error ?: s.artist, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = if (conn.error != null) Mamba.Gold else Mamba.Muted, fontSize = 12.sp,
                )
            }
            if (conn.isBuffering) {
                CircularProgressIndicator(color = Mamba.Green, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
            } else {
                IconButton(onClick = { conn.toggle() }) {
                    Icon(if (conn.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = "Tocar")
                }
            }
            IconButton(onClick = { conn.next() }) { Icon(Icons.Default.SkipNext, contentDescription = "Siguiente") }
        }
    }
}

@Composable
private fun FullPlayer(conn: PlayerConnection, onClose: () -> Unit) {
    val s = conn.current ?: return
    val favs by MusicRepo.favorites.collectAsState()
    val favorite = favs.any { it.id == s.id }
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }

    // La carátula "respira" mientras suena, como una mamba al acecho.
    val breathe = rememberInfiniteTransition(label = "respira")
    val scale by breathe.animateFloat(
        initialValue = 1f,
        targetValue = if (conn.isPlaying) 1.03f else 1f,
        animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Reverse),
        label = "escala",
    )

    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF173A25), Mamba.Black, Mamba.Black)))
            .clickable(enabled = false) {}
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) {
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Cerrar", modifier = Modifier.size(32.dp))
            }
            Text(
                "🐍 Sonando en MambaMusic", color = Mamba.Muted, fontSize = 13.sp,
                modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Spacer(Modifier.size(48.dp))
        }
        Spacer(Modifier.weight(0.5f))
        AsyncImage(
            model = s.thumb, contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().aspectRatio(1f).scale(scale)
                .clip(RoundedCornerShape(28.dp))
                .border(2.dp, Brush.linearGradient(listOf(Mamba.Lime, Mamba.Deep)), RoundedCornerShape(28.dp))
                .background(Mamba.Card),
        )
        Spacer(Modifier.weight(0.5f))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(s.title, fontSize = 22.sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(s.artist, fontSize = 16.sp, color = Mamba.Muted, maxLines = 1)
            }
            IconButton(onClick = { MusicRepo.toggleFavorite(s) }) {
                Icon(
                    if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = "Guarida",
                    tint = if (favorite) Mamba.Green else Mamba.Text,
                    modifier = Modifier.size(30.dp),
                )
            }
        }
        conn.error?.let { Text(it, color = Mamba.Gold, modifier = Modifier.padding(top = 6.dp)) }

        val duration = conn.duration.coerceAtLeast(1)
        Slider(
            value = if (dragging) dragValue else (conn.position.toFloat() / duration).coerceIn(0f, 1f),
            onValueChange = { dragging = true; dragValue = it },
            onValueChangeFinished = {
                conn.seekTo((dragValue * duration).toLong())
                dragging = false
            },
            colors = SliderDefaults.colors(
                thumbColor = Mamba.Lime,
                activeTrackColor = Mamba.Green,
                inactiveTrackColor = Mamba.Card,
            ),
            modifier = Modifier.padding(top = 12.dp),
        )
        Row(Modifier.fillMaxWidth()) {
            Text(formatDuration(conn.position / 1000).ifEmpty { "0:00" }, color = Mamba.Muted, fontSize = 12.sp)
            Spacer(Modifier.weight(1f))
            Text(formatDuration(conn.duration / 1000), color = Mamba.Muted, fontSize = 12.sp)
        }
        Row(
            Modifier.fillMaxWidth().padding(vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { conn.toggleShuffle() }) {
                Icon(Icons.Default.Shuffle, contentDescription = "Al azar",
                    tint = if (conn.shuffle) Mamba.Green else Mamba.Muted)
            }
            IconButton(onClick = { conn.previous() }, modifier = Modifier.size(56.dp)) {
                Icon(Icons.Default.SkipPrevious, contentDescription = "Anterior", modifier = Modifier.size(40.dp))
            }
            Box(
                Modifier.size(76.dp).clip(CircleShape)
                    .background(Brush.linearGradient(listOf(Mamba.Lime, Mamba.Green, Mamba.Deep)))
                    .clickable { conn.toggle() },
                contentAlignment = Alignment.Center,
            ) {
                if (conn.isBuffering) {
                    CircularProgressIndicator(color = Mamba.Black, strokeWidth = 3.dp, modifier = Modifier.size(32.dp))
                } else {
                    Icon(
                        if (conn.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = "Tocar", tint = Mamba.Black, modifier = Modifier.size(42.dp),
                    )
                }
            }
            IconButton(onClick = { conn.next() }, modifier = Modifier.size(56.dp)) {
                Icon(Icons.Default.SkipNext, contentDescription = "Siguiente", modifier = Modifier.size(40.dp))
            }
            IconButton(onClick = { conn.cycleRepeat() }) {
                Icon(
                    if (conn.repeatMode == androidx.media3.common.Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne
                    else Icons.Default.Repeat,
                    contentDescription = "Repetir",
                    tint = if (conn.repeatMode != androidx.media3.common.Player.REPEAT_MODE_OFF) Mamba.Green else Mamba.Muted,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

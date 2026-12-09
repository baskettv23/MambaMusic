package com.mambamusic.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.mambamusic.app.data.Library
import com.mambamusic.app.data.Mix
import com.mambamusic.app.data.Playlist
import com.mambamusic.app.data.Song

/** Estado compartido de los diálogos de playlists. */
object PlaylistUi {
    /** Canciones esperando a que escojas una playlist. */
    var adding by mutableStateOf<List<Song>?>(null)
    /** Pedir nombre para una playlist nueva (o renombrar: id). */
    var naming by mutableStateOf<Pair<String?, List<Song>>?>(null)
    var toast by mutableStateOf<String?>(null)
}

/** Portada de playlist: mosaico 2x2 con las primeras carátulas. */
@Composable
fun PlaylistCover(p: Playlist, size: Dp) {
    val pal = LocalPalette.current
    val thumbs = p.songs.map { it.thumb }.filter { it.isNotBlank() }.distinct().take(4)
    Box(Modifier.size(size).background(pal.card), contentAlignment = Alignment.Center) {
        when {
            thumbs.isEmpty() -> Text("📃", fontSize = (size.value * 0.4f).sp)
            thumbs.size < 4 -> AsyncImage(thumbs[0], null, Modifier.size(size), contentScale = ContentScale.Crop)
            else -> Column {
                Row {
                    AsyncImage(thumbs[0], null, Modifier.size(size / 2), contentScale = ContentScale.Crop)
                    AsyncImage(thumbs[1], null, Modifier.size(size / 2), contentScale = ContentScale.Crop)
                }
                Row {
                    AsyncImage(thumbs[2], null, Modifier.size(size / 2), contentScale = ContentScale.Crop)
                    AsyncImage(thumbs[3], null, Modifier.size(size / 2), contentScale = ContentScale.Crop)
                }
            }
        }
    }
}

/** Portada de un mix: degradado de color con la carátula de la canción semilla. */
@Composable
fun MixCover(m: Mix, size: Dp) {
    val c = Color(m.color)
    Box(Modifier.size(size).background(Brush.linearGradient(listOf(c, lerp(c, Color.Black, 0.65f))))) {
        AsyncImage(
            m.seed.thumb, null, contentScale = ContentScale.Crop,
            modifier = Modifier.align(Alignment.BottomEnd).padding(size * 0.08f).size(size * 0.5f)
                .clip(RoundedCornerShape(size * 0.04f)),
        )
        Text(
            "${m.emoji}\n${m.title}", color = Color.White, fontWeight = FontWeight.Black,
            fontSize = (size.value * 0.105f).sp, lineHeight = (size.value * 0.12f).sp,
            modifier = Modifier.padding(size * 0.08f).width(size * 0.85f),
        )
    }
}

/** Diálogos de "Añadir a playlist" y "Nueva playlist". Va en la raíz de la app. */
@Composable
fun PlaylistDialogs() {
    val p = LocalPalette.current
    val t = LocalTxt.current
    val playlists by Library.playlists.collectAsState()

    PlaylistUi.adding?.let { songs ->
        AlertDialog(
            onDismissRequest = { PlaylistUi.adding = null },
            containerColor = p.surface,
            title = { Text(t.addToPlaylist, color = p.text) },
            text = {
                LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    item {
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable {
                                PlaylistUi.adding = null
                                PlaylistUi.naming = null to songs
                            }.padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(48.dp).clip(RoundedCornerShape(4.dp)).background(p.card), contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.Add, null, tint = p.text)
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(t.newPlaylist, color = p.text, fontWeight = FontWeight.Bold)
                        }
                    }
                    items(playlists) { pl ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable {
                                Library.addAll(pl.id, songs)
                                PlaylistUi.toast = "${t.addedTo} ${pl.name}"
                                PlaylistUi.adding = null
                            }.padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.clip(RoundedCornerShape(4.dp))) { PlaylistCover(pl, 48.dp) }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(pl.name, color = p.text, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${pl.songs.size} ${t.songs}", color = p.muted, fontSize = 13.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { PlaylistUi.adding = null }) { Text(t.cancel, color = p.muted) } },
        )
    }

    PlaylistUi.naming?.let { (renameId, songs) ->
        var name by remember(renameId) { mutableStateOf(renameId?.let { Library.get(it)?.name } ?: "") }
        AlertDialog(
            onDismissRequest = { PlaylistUi.naming = null },
            containerColor = p.surface,
            title = { Text(if (renameId != null) t.rename else t.newPlaylist, color = p.text) },
            text = {
                OutlinedTextField(
                    value = name, onValueChange = { name = it }, singleLine = true,
                    placeholder = { Text(t.playlistName) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = p.accent, focusedTextColor = p.text, unfocusedTextColor = p.text,
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (renameId != null) Library.rename(renameId, name)
                    else {
                        val pl = Library.create(name)
                        if (songs.isNotEmpty()) {
                            Library.addAll(pl.id, songs)
                            PlaylistUi.toast = "${t.addedTo} ${pl.name}"
                        }
                    }
                    PlaylistUi.naming = null
                }) { Text(if (renameId != null) t.ok else t.create, color = p.accent, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { PlaylistUi.naming = null }) { Text(t.cancel, color = p.muted) } },
        )
    }
}

/** Avisito abajo ("Añadida a…"). */
@Composable
fun Toast() {
    val p = LocalPalette.current
    val msg = PlaylistUi.toast ?: return
    androidx.compose.runtime.LaunchedEffect(msg) {
        kotlinx.coroutines.delay(2200)
        PlaylistUi.toast = null
    }
    Box(Modifier.fillMaxSize().padding(bottom = 170.dp), contentAlignment = Alignment.BottomCenter) {
        Text(
            msg, color = Color.Black, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color.White).padding(horizontal = 16.dp, vertical = 10.dp),
        )
    }
}

@Suppress("unused")
private val keepImports = Arrangement.Center

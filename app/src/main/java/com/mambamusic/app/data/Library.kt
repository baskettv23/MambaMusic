package com.mambamusic.app.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class Playlist(val id: String, val name: String, val songs: List<Song>)

/** Un mix armado con lo que más escuchas. */
data class Mix(
    val key: String,
    val title: String,
    val subtitle: String,
    val color: Long,
    val emoji: String,
    val seed: Song,
)

/** Tus playlists, lo que más escuchas y los mixes para ti. */
object Library {
    private lateinit var prefs: SharedPreferences

    private val _playlists = MutableStateFlow<List<Playlist>>(emptyList())
    val playlists: StateFlow<List<Playlist>> = _playlists

    /** Veces que se ha tocado cada canción y cada artista. */
    private val songPlays = ConcurrentHashMap<String, Int>()
    private val artistPlays = ConcurrentHashMap<String, Int>()
    private val playedSongs = ConcurrentHashMap<String, Song>()

    private val _mixes = MutableStateFlow<List<Mix>>(emptyList())
    val mixes: StateFlow<List<Mix>> = _mixes
    private val mixCache = ConcurrentHashMap<String, Pair<Int, List<Song>>>()

    fun init(context: Context) {
        if (::prefs.isInitialized) return
        prefs = context.applicationContext.getSharedPreferences("biblioteca", Context.MODE_PRIVATE)
        _playlists.value = runCatching {
            val arr = JSONArray(prefs.getString("playlists", "[]"))
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val songs = o.getJSONArray("songs")
                Playlist(o.getString("id"), o.getString("name"), (0 until songs.length()).map { Song.fromJson(songs.getJSONObject(it)) })
            }
        }.getOrDefault(emptyList())
        runCatching {
            val o = JSONObject(prefs.getString("stats", "{}") ?: "{}")
            o.optJSONObject("songs")?.let { s -> s.keys().forEach { songPlays[it] = s.getInt(it) } }
            o.optJSONObject("artists")?.let { s -> s.keys().forEach { artistPlays[it] = s.getInt(it) } }
            o.optJSONArray("played")?.let { a -> (0 until a.length()).forEach { val s = Song.fromJson(a.getJSONObject(it)); playedSongs[s.id] = s } }
        }
        rebuildMixes()
    }

    // ---------- Playlists ----------

    fun create(name: String, first: Song? = null): Playlist {
        val p = Playlist(UUID.randomUUID().toString().take(8), name.trim().ifBlank { "Mi playlist" }, listOfNotNull(first))
        _playlists.value = _playlists.value + p
        savePlaylists()
        return p
    }

    fun rename(id: String, name: String) = edit(id) { it.copy(name = name.trim().ifBlank { it.name }) }
    fun delete(id: String) {
        _playlists.value = _playlists.value.filterNot { it.id == id }
        savePlaylists()
    }
    fun add(id: String, song: Song) = edit(id) { p -> if (p.songs.any { it.id == song.id }) p else p.copy(songs = p.songs + song) }
    fun addAll(id: String, songs: List<Song>) = edit(id) { p ->
        val known = p.songs.map { it.id }.toHashSet()
        p.copy(songs = p.songs + songs.filter { known.add(it.id) })
    }
    fun remove(id: String, songId: String) = edit(id) { p -> p.copy(songs = p.songs.filterNot { it.id == songId }) }
    fun move(id: String, from: Int, to: Int) = edit(id) { p ->
        if (from !in p.songs.indices || to !in p.songs.indices) p
        else p.copy(songs = p.songs.toMutableList().apply { add(to, removeAt(from)) })
    }
    fun get(id: String) = _playlists.value.firstOrNull { it.id == id }

    private fun edit(id: String, change: (Playlist) -> Playlist) {
        _playlists.value = _playlists.value.map { if (it.id == id) change(it) else it }
        savePlaylists()
    }

    private fun savePlaylists() {
        val arr = JSONArray()
        _playlists.value.forEach { p ->
            val songs = JSONArray().apply { p.songs.forEach { put(it.toJson()) } }
            arr.put(JSONObject().put("id", p.id).put("name", p.name).put("songs", songs))
        }
        prefs.edit().putString("playlists", arr.toString()).apply()
    }

    // ---------- Lo que más escuchas ----------

    fun recordPlay(song: Song) {
        if (song.id.isBlank()) return
        songPlays.merge(song.id, 1) { a, b -> a + b }
        mainArtist(song.artist)?.let { artistPlays.merge(it, 1) { a, b -> a + b } }
        playedSongs[song.id] = song
        val o = JSONObject()
            .put("songs", JSONObject(songPlays.toMap()))
            .put("artists", JSONObject(artistPlays.toMap()))
            .put("played", JSONArray().apply {
                playedSongs.values.sortedByDescending { songPlays[it.id] ?: 0 }.take(300).forEach { put(it.toJson()) }
            })
        prefs.edit().putString("stats", o.toString()).apply()
        if ((songPlays[song.id] ?: 0) <= 2) rebuildMixes()
    }

    fun topSongs(n: Int = 50): List<Song> =
        playedSongs.values.sortedByDescending { songPlays[it.id] ?: 0 }.take(n)

    fun topArtists(n: Int = 5): List<String> =
        artistPlays.entries.sortedByDescending { it.value }.take(n).map { it.key }

    private fun mainArtist(artist: String): String? =
        artist.split(",", "&", " x ", " X ", " feat", " ft.").firstOrNull()?.trim()?.ifBlank { null }

    // ---------- Mixes para ti ----------

    private val colors = listOf(0xFFE8743B, 0xFF8C7BFF, 0xFF3CEB7E, 0xFFFF5D8F, 0xFF33C3F0, 0xFFF2C14E)

    fun rebuildMixes() {
        val top = topSongs(100)
        if (top.isEmpty()) {
            val favs = MusicRepo.favorites.value
            if (favs.isEmpty()) { _mixes.value = emptyList(); return }
        }
        val pool = (top + MusicRepo.favorites.value).distinctBy { it.id }
        if (pool.isEmpty()) { _mixes.value = emptyList(); return }
        val day = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
        val out = mutableListOf<Mix>()
        out += Mix("daily", "Tu mix diario", "Lo tuyo y algo parecido", colors[0], "🔥", pool[day % minOf(pool.size, 10)])
        topArtists(3).forEachIndexed { i, artist ->
            val seed = pool.firstOrNull { mainArtist(it.artist) == artist } ?: return@forEachIndexed
            out += Mix("artist:$artist", "Mix de $artist", "$artist y artistas parecidos", colors[(i + 1) % colors.size], "🎤", seed)
        }
        val favs = MusicRepo.favorites.value
        if (favs.isNotEmpty()) {
            out += Mix("discover", "Descubre algo nuevo", "Canciones que no has escuchado", colors[4], "🧭", favs[day % favs.size])
        }
        if (favs.size >= 3) {
            out += Mix("favs", "Tus favoritas mezcladas", "Tus ❤ con sorpresas", colors[5], "💚", favs[(day + 1) % favs.size])
        }
        _mixes.value = out
    }

    fun mix(key: String) = _mixes.value.firstOrNull { it.key == key }

    /** Canciones del mix (cambia cada día). Llamar fuera del hilo principal. */
    fun mixSongs(key: String): List<Song> {
        val day = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
        mixCache[key]?.let { (d, songs) -> if (d == day) return songs }
        val m = mix(key) ?: return emptyList()
        val radio = runCatching { MusicRepo.radio(m.seed.id) }.getOrDefault(emptyList())
        val heard = songPlays.keys
        val songs = when {
            key == "discover" -> listOf(m.seed) + radio.filter { it.id !in heard }
            key == "favs" -> (MusicRepo.favorites.value.shuffled(java.util.Random(day.toLong())).take(15) + radio.take(15))
                .shuffled(java.util.Random(day.toLong() + 7))
            key.startsWith("artist:") -> listOf(m.seed) + radio
            else -> {
                // Mix diario: tus más escuchadas intercaladas con canciones parecidas.
                val mine = topSongs(30).shuffled(java.util.Random(day.toLong())).take(12)
                val fresh = radio.filter { it.id !in heard }.take(18)
                val out = mutableListOf<Song>()
                val a = mine.iterator(); val b = fresh.iterator()
                while (a.hasNext() || b.hasNext()) {
                    if (a.hasNext()) out += a.next()
                    if (b.hasNext()) out += b.next()
                    if (b.hasNext()) out += b.next()
                }
                out
            }
        }.distinctBy { it.id }
        if (songs.isNotEmpty()) mixCache[key] = day to songs
        return songs
    }
}

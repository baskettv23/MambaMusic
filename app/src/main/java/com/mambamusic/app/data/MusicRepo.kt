package com.mambamusic.app.data

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import okhttp3.OkHttpClient
import org.json.JSONArray
import org.schabi.newpipe.extractor.InfoItem
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.channel.ChannelInfoItem
import org.schabi.newpipe.extractor.playlist.PlaylistInfo
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/** Dirección de audio lista para reproducir. */
data class ResolvedStream(
    val url: String,
    val contentLength: Long,
    val createdAt: Long,
    /** true = cliente ANDROID_VR (GET normal con su User-Agent); false = NewPipe (POST + range). */
    val direct: Boolean = false,
    val userAgent: String? = null,
    val loudnessDb: Double? = null,
    val source: String = "NewPipe",
)

/**
 * Todo lo de la música: buscar, manadas (géneros), sacar el audio,
 * y la guarida (favoritos y recientes).
 */
object MusicRepo {

    lateinit var http: OkHttpClient
        private set
    private lateinit var prefs: SharedPreferences

    private val streamCache = ConcurrentHashMap<String, ResolvedStream>()
    private val songCache = ConcurrentHashMap<String, Song>()
    private val listCache = ConcurrentHashMap<String, Pair<Long, List<Song>>>()

    private val _favorites = MutableStateFlow<List<Song>>(emptyList())
    val favorites: StateFlow<List<Song>> = _favorites
    private val _recents = MutableStateFlow<List<Song>>(emptyList())
    val recents: StateFlow<List<Song>> = _recents

    @Volatile private var initialized = false

    @Synchronized
    fun init(context: Context) {
        if (initialized) return
        http = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
        NewPipe.init(NpDownloader(http), Localization("es", "US"), ContentCountry("US"))
        prefs = context.applicationContext.getSharedPreferences("guarida", Context.MODE_PRIVATE)
        _favorites.value = load("favs")
        _recents.value = load("recents")
        (_favorites.value + _recents.value).forEach { songCache[it.id] = it }
        initialized = true
    }

    // ---------- Búsqueda ----------

    /** Un artista de YouTube Music. */
    data class Artist(val name: String, val thumb: String)

    private val artistThumbs = ConcurrentHashMap<String, String>()
    fun artistThumb(name: String) = artistThumbs[name] ?: ""

    /**
     * Búsqueda por páginas: la primera trae ~20 canciones y [more] va trayendo más,
     * así un artista como Daddy Yankee sale con todo su catálogo.
     */
    class SongSearch(val query: String) {
        private val service = ServiceList.YouTube
        private val handler = service.searchQHFactory.fromQuery(
            query, listOf(YoutubeSearchQueryHandlerFactory.MUSIC_SONGS), ""
        )
        private var next: Page? = null
        private var started = false
        val songs = mutableListOf<Song>()
        val hasMore: Boolean get() = !started || Page.isValid(next)

        /** Trae la siguiente página. Devuelve todas las canciones hasta ahora. */
        @Synchronized
        fun more(): List<Song> {
            if (started && !Page.isValid(next)) return songs.toList()
            val items: List<InfoItem> = if (!started) {
                val info = SearchInfo.getInfo(service, handler)
                next = info.nextPage
                info.relatedItems
            } else {
                val page = SearchInfo.getMoreItems(service, handler, next)
                next = page.nextPage
                page.items
            }
            started = true
            val known = songs.map { it.id }.toHashSet()
            songs += MusicRepo.toSongs(items).filter { known.add(it.id) }
            return songs.toList()
        }
    }

    /** Busca canciones en YouTube Music (varias páginas). Llamar fuera del hilo principal. */
    fun search(query: String, pages: Int = 3): List<Song> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        val cacheKey = "$q#$pages"
        listCache[cacheKey]?.let { (time, songs) ->
            if (System.currentTimeMillis() - time < 30 * 60_000) return songs
        }
        val s = SongSearch(q)
        var songs = s.more()
        var n = 1
        while (n < pages && s.hasMore) {
            songs = runCatching { s.more() }.getOrDefault(songs)
            n++
        }
        listCache[cacheKey] = System.currentTimeMillis() to songs
        return songs
    }

    /** Busca artistas (para el carrusel de artistas en Buscar). */
    fun searchArtists(query: String): List<Artist> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        val service = ServiceList.YouTube
        val handler = service.searchQHFactory.fromQuery(
            q, listOf(YoutubeSearchQueryHandlerFactory.MUSIC_ARTISTS), ""
        )
        return SearchInfo.getInfo(service, handler).relatedItems
            .filterIsInstance<ChannelInfoItem>()
            .map { Artist(it.name ?: "", it.thumbnails.maxByOrNull { t -> t.height }?.url ?: "") }
            .filter { it.name.isNotBlank() }
            .distinctBy { it.name.lowercase() }
            .take(10)
            .onEach { artistThumbs[it.name] = it.thumb }
    }

    /** Un álbum de YouTube Music. */
    data class Album(val name: String, val artist: String, val thumb: String, val url: String, val year: String = "")

    private val albums = ConcurrentHashMap<String, Album>()
    fun album(url: String): Album? = albums[url]

    /** Busca álbumes. */
    fun searchAlbums(query: String): List<Album> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        val service = ServiceList.YouTube
        val handler = service.searchQHFactory.fromQuery(
            q, listOf(YoutubeSearchQueryHandlerFactory.MUSIC_ALBUMS), ""
        )
        return SearchInfo.getInfo(service, handler).relatedItems
            .filterIsInstance<PlaylistInfoItem>()
            .map {
                Album(
                    name = it.name ?: "",
                    artist = cleanArtist(it.uploaderName),
                    thumb = it.thumbnails.maxByOrNull { t -> t.height }?.url ?: "",
                    url = it.url,
                    year = it.description?.content?.let { d -> Regex("(19|20)\\d{2}").find(d)?.value } ?: "",
                )
            }
            .filter { it.name.isNotBlank() }
            .distinctBy { it.url }
            .take(20)
            .onEach { albums[it.url] = it }
    }

    /** Todas las canciones de un álbum, en orden. */
    fun albumSongs(url: String): List<Song> {
        val service = ServiceList.YouTube
        val info = PlaylistInfo.getInfo(service, url)
        val cover = albums[url]?.thumb?.ifBlank { null }
            ?: info.thumbnails.maxByOrNull { it.height }?.url
        if (albums[url] == null) {
            albums[url] = Album(info.name ?: "", cleanArtist(info.uploaderName), cover ?: "", url)
        }
        val items = info.relatedItems.toMutableList()
        var next = info.nextPage
        var guard = 0
        while (Page.isValid(next) && guard < 10) {
            val page = PlaylistInfo.getMoreItems(service, url, next)
            items += page.items
            next = page.nextPage
            guard++
        }
        val artist = albums[url]?.artist.orEmpty()
        return toSongs(items).map { song ->
            song.copy(
                thumb = cover ?: song.thumb,
                artist = song.artist.ifBlank { artist },
            )
        }.onEach { songCache[it.id] = it }
    }

    /** Todo lo de un artista: muchas páginas de canciones, primero las suyas. */
    fun artistSongs(name: String): List<Song> {
        val all = search(name, pages = 8)
        val key = name.lowercase()
        val (mine, others) = all.partition { it.artist.lowercase().contains(key) }
        return mine + others
    }

    private fun toSongs(items: List<InfoItem>): List<Song> {
        val songs = items
            .filterIsInstance<StreamInfoItem>()
            .mapNotNull { item ->
                val id = videoIdFromUrl(item.url) ?: return@mapNotNull null
                Song(
                    id = id,
                    title = item.name ?: "",
                    artist = cleanArtist(item.uploaderName),
                    thumb = item.thumbnails.maxByOrNull { it.height }?.url
                        ?: "https://i.ytimg.com/vi/$id/hqdefault.jpg",
                    durationSec = item.duration.coerceAtLeast(0),
                )
            }
            .distinctBy { it.id }
        songs.forEach { songCache[it.id] = it }
        return songs
    }

    fun manada(key: String): List<Song> {
        val m = Manadas.byKey(key) ?: return emptyList()
        return search(m.query)
    }

    fun cachedSong(id: String): Song? = songCache[id]

    // ---------- Audio ----------

    /**
     * Saca la dirección del audio de una canción. Llamar fuera del hilo principal.
     * Primero prueba InnerTube con el cliente ANDROID_VR (como VIVI Music) y si falla usa NewPipe.
     */
    fun resolveStream(videoId: String, forceRefresh: Boolean = false, avoidDirect: Boolean = false): ResolvedStream {
        if (!forceRefresh) {
            streamCache[videoId]?.let {
                if (System.currentTimeMillis() - it.createdAt < 3 * 60 * 60_000) return it
            }
        }
        val vr = if (avoidDirect) null else runCatching { InnerTube.playerVr(videoId) }.getOrNull()
        val resolved = if (vr != null) {
            ResolvedStream(
                url = vr.url,
                contentLength = vr.contentLength,
                createdAt = System.currentTimeMillis(),
                direct = true,
                userAgent = vr.userAgent,
                loudnessDb = vr.loudnessDb,
                source = "YouTube Music (VR)",
            )
        } else {
            resolveWithNewPipe(videoId)
        }
        streamCache[videoId] = resolved
        return resolved
    }

    private fun resolveWithNewPipe(videoId: String): ResolvedStream {
        val info = StreamInfo.getInfo(ServiceList.YouTube, "https://www.youtube.com/watch?v=$videoId")
        val audio = info.audioStreams
            .filter { it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP && it.isUrl }
        val best = InnerTube.AUDIO_ITAGS.firstNotNullOfOrNull { itag -> audio.firstOrNull { it.itag == itag } }
            ?: audio.maxByOrNull { if (it.averageBitrate > 0) it.averageBitrate else it.bitrate }
            ?: throw IOException("No se encontró audio para esta canción")

        if (!songCache.containsKey(videoId)) {
            songCache[videoId] = Song(
                id = videoId,
                title = info.name ?: "",
                artist = cleanArtist(info.uploaderName),
                thumb = info.thumbnails.maxByOrNull { it.height }?.url ?: "",
                durationSec = info.duration,
            )
        }
        return ResolvedStream(
            url = best.content,
            contentLength = best.itagItem?.contentLength ?: -1L,
            createdAt = System.currentTimeMillis(),
            source = "NewPipe",
        )
    }

    /** Volumen medido por YouTube, si ya lo tenemos. */
    fun knownLoudness(videoId: String): Double? = streamCache[videoId]?.loudnessDb

    /** Radio: canciones parecidas a esta. */
    fun radio(videoId: String): List<Song> {
        val songs = InnerTube.radio(videoId).filter { it.id != videoId }
        songs.forEach { songCache[it.id] = it }
        return songs
    }

    fun forgetStream(videoId: String) {
        streamCache.remove(videoId)
    }

    // ---------- Guarida (favoritos y recientes) ----------

    fun isFavorite(id: String) = _favorites.value.any { it.id == id }

    fun toggleFavorite(song: Song): Boolean {
        val now = !isFavorite(song.id)
        _favorites.value = if (now) listOf(song) + _favorites.value
        else _favorites.value.filterNot { it.id == song.id }
        save("favs", _favorites.value)
        return now
    }

    fun addRecent(song: Song) {
        if (song.id.isBlank()) return
        songCache[song.id] = song
        _recents.value = (listOf(song) + _recents.value.filterNot { it.id == song.id }).take(60)
        save("recents", _recents.value)
        Library.recordPlay(song)
    }

    private fun load(key: String): List<Song> = try {
        val arr = JSONArray(prefs.getString(key, "[]"))
        (0 until arr.length()).map { Song.fromJson(arr.getJSONObject(it)) }
    } catch (e: Exception) {
        emptyList()
    }

    private fun save(key: String, songs: List<Song>) {
        val arr = JSONArray()
        songs.forEach { arr.put(it.toJson()) }
        prefs.edit().putString(key, arr.toString()).apply()
    }

    // ---------- Utilidades ----------

    fun videoIdFromUrl(url: String?): String? {
        if (url.isNullOrBlank()) return null
        val uri = Uri.parse(url)
        uri.getQueryParameter("v")?.let { return it }
        if (uri.host?.contains("youtu.be") == true) return uri.lastPathSegment
        return null
    }

    fun videoIdFromUri(uri: Uri): String? =
        if (uri.scheme == "mamba") uri.lastPathSegment else videoIdFromUrl(uri.toString())

    private fun cleanArtist(name: String?): String =
        (name ?: "").removeSuffix(" - Topic").trim()
}

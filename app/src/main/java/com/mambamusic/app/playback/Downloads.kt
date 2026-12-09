package com.mambamusic.app.playback

import android.content.Context
import android.content.SharedPreferences
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import com.mambamusic.app.data.MusicRepo
import com.mambamusic.app.data.Song
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import java.io.File
import java.util.concurrent.Executors

/** Descargas de verdad: se quedan en el teléfono hasta que las borres. */
object Downloads {
    private lateinit var prefs: SharedPreferences
    lateinit var cache: SimpleCache
        private set

    private val _done = MutableStateFlow<List<Song>>(emptyList())
    val done: StateFlow<List<Song>> = _done

    /** Canciones bajando ahora: id -> progreso (0..1). */
    private val _progress = MutableStateFlow<Map<String, Float>>(emptyMap())
    val progress: StateFlow<Map<String, Float>> = _progress

    private val worker = Executors.newSingleThreadExecutor()

    @Synchronized
    fun init(context: Context) {
        if (::prefs.isInitialized) return
        val app = context.applicationContext
        prefs = app.getSharedPreferences("descargas", Context.MODE_PRIVATE)
        cache = SimpleCache(File(app.filesDir, "descargas"), NoOpCacheEvictor(), StandaloneDatabaseProvider(app))
        _done.value = runCatching {
            val arr = JSONArray(prefs.getString("songs", "[]"))
            (0 until arr.length()).map { Song.fromJson(arr.getJSONObject(it)) }
        }.getOrDefault(emptyList())
    }

    fun isDownloaded(id: String) = _done.value.any { it.id == id }

    fun download(songs: List<Song>) {
        songs.filter { !isDownloaded(it.id) && !_progress.value.containsKey(it.id) }.forEach { song ->
            _progress.value = _progress.value + (song.id to 0f)
            worker.execute { run(song) }
        }
    }

    private fun run(song: Song) {
        try {
            val source = CacheDataSource(cache, YtDataSource(MusicRepo.http))
            val spec = DataSpec.Builder().setUri(song.uri).build()
            CacheWriter(source, spec, null) { requestLength, bytesCached, _ ->
                if (requestLength > 0) {
                    _progress.value = _progress.value + (song.id to (bytesCached.toFloat() / requestLength).coerceIn(0f, 1f))
                }
            }.cache()
            _done.value = listOf(song) + _done.value.filterNot { it.id == song.id }
            save()
        } catch (e: Exception) {
            // Falló (sin internet, etc.). Lo bajado se queda y se reanuda la próxima vez.
        } finally {
            _progress.value = _progress.value - song.id
        }
    }

    fun remove(song: Song) {
        _done.value = _done.value.filterNot { it.id == song.id }
        save()
        worker.execute { runCatching { cache.removeResource(song.uri.toString()) } }
    }

    fun sizeBytes(): Long = runCatching { cache.cacheSpace }.getOrDefault(0L)

    private fun save() {
        val arr = JSONArray()
        _done.value.forEach { arr.put(it.toJson()) }
        prefs.edit().putString("songs", arr.toString()).apply()
    }
}

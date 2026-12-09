package com.mambamusic.app.playback

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.CommandButton
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaConstants
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaLibraryService.LibraryParams
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.ListeningExecutorService
import com.google.common.util.concurrent.MoreExecutors
import android.os.Handler
import android.os.Looper
import com.mambamusic.app.data.Extras
import com.mambamusic.app.data.Manadas
import com.mambamusic.app.data.Settings
import com.mambamusic.app.data.MusicRepo
import com.mambamusic.app.data.Song
import com.mambamusic.app.ui.MainActivity
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/**
 * El corazón de MambaMusic: reproduce la música en segundo plano y le enseña
 * la biblioteca a Android Auto (Selva, Guarida, Manadas y búsqueda por voz).
 */
class PlaybackService : MediaLibraryService() {

    private lateinit var player: ExoPlayer
    private lateinit var session: MediaLibrarySession
    private val executor: ListeningExecutorService =
        MoreExecutors.listeningDecorator(Executors.newFixedThreadPool(4))

    /** Lista de donde salió cada canción, para que Android Auto toque la lista completa. */
    private val parentOf = ConcurrentHashMap<String, List<Song>>()
    private val searchResults = ConcurrentHashMap<String, List<Song>>()

    private val main = Handler(Looper.getMainLooper())
    @Volatile private var skipSegments: List<Pair<Long, Long>> = emptyList()
    private var extrasFor: String? = null

    /** Revisa cada medio segundo si hay que saltar una parte sin música. */
    private val skipper = object : Runnable {
        override fun run() {
            if (Settings.now.skipNoMusic && player.isPlaying) {
                val pos = player.currentPosition
                skipSegments.firstOrNull { pos >= it.first && pos < it.second - 500 }?.let {
                    val dur = player.duration
                    if (dur > 0 && it.second >= dur - 1000) player.seekToNextMediaItem()
                    else player.seekTo(it.second)
                }
            }
            if (!Settings.now.normalize && player.volume < 1f) player.volume = 1f
            main.postDelayed(this, 500)
        }
    }

    /** Volumen parejo y partes sin música de la canción que suena. */
    private fun loadExtras() {
        val id = player.currentMediaItem?.mediaId ?: return
        if (id == extrasFor) return
        extrasFor = id
        skipSegments = emptyList()
        player.volume = 1f
        executor.execute {
            val settings = Settings.now
            // Espera un momento a que el audio se resuelva (InnerTube trae el volumen medido).
            var waited = 0
            while (MusicRepo.knownLoudness(id) == null && waited < 4000) {
                Thread.sleep(250); waited += 250
            }
            val volume = if (settings.normalize) Extras.volumeFor(Extras.loudnessDb(id)) else 1f
            val segs = Extras.noMusicSegments(id)
            main.post {
                if (player.currentMediaItem?.mediaId == id) {
                    player.volume = if (Settings.now.normalize) volume else 1f
                    skipSegments = segs
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        Settings.init(this)
        MusicRepo.init(this)
        com.mambamusic.app.data.Library.init(this)
        Downloads.init(this)

        player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(
                DefaultMediaSourceFactory(
                    // Primero las descargas, después lo guardado al escuchar, y si no, internet.
                    CacheDataSource.Factory()
                        .setCache(Downloads.cache)
                        .setCacheWriteDataSinkFactory(null)
                        .setUpstreamDataSourceFactory(
                            CacheDataSource.Factory()
                                .setCache(AudioCache.get(this))
                                .setUpstreamDataSourceFactory(YtDataSource.Factory(MusicRepo.http))
                                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
                        )
                )
            )
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                mediaItem?.let { MusicRepo.addRecent(Song.fromMediaItem(it)) }
                refreshButtons()
                loadExtras()
                maybeAddRadio()
                if (sleepAtEndOfSong && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                    sleepAtEndOfSong = false
                    player.pause()
                }
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                Eq.attach(audioSessionId, Settings.now)
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                // Si una canción falla, sigue con la próxima.
                if (player.hasNextMediaItem()) {
                    player.seekToNextMediaItem()
                    player.prepare()
                    player.play()
                }
            }
        })

        val openApp = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        session = MediaLibrarySession.Builder(this, player, LibraryCallback())
            .setSessionActivity(openApp)
            .build()
        refreshButtons()
        main.post(skipper)
        Eq.attach(player.audioSessionId, Settings.now)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!player.playWhenReady || player.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        main.removeCallbacks(skipper)
        main.removeCallbacks(sleepRunnable)
        Eq.release()
        session.release()
        player.release()
        executor.shutdown()
        super.onDestroy()
    }

    // ---------- Radio automática (como VIVI Music) ----------

    private var radioFor: String? = null

    private fun maybeAddRadio() {
        if (!Settings.now.autoRadio) return
        val count = player.mediaItemCount
        if (count == 0 || player.currentMediaItemIndex < count - 2) return
        val seed = player.currentMediaItem?.mediaId ?: return
        if (seed == radioFor) return
        radioFor = seed
        executor.execute {
            val songs = runCatching { MusicRepo.radio(seed) }.getOrDefault(emptyList())
            main.post {
                val inQueue = (0 until player.mediaItemCount).map { player.getMediaItemAt(it).mediaId }.toSet()
                val fresh = songs.filter { it.id !in inQueue }.take(25)
                if (fresh.isNotEmpty()) {
                    fresh.forEach { parentOf[it.id] = fresh }
                    player.addMediaItems(fresh.map { it.toMediaItem() })
                }
            }
        }
    }

    // ---------- Temporizador para dormir ----------

    private var sleepAtEndOfSong = false
    private val sleepRunnable = Runnable { player.pause() }

    private fun setSleep(minutes: Int) {
        main.removeCallbacks(sleepRunnable)
        sleepAtEndOfSong = false
        when {
            minutes > 0 -> main.postDelayed(sleepRunnable, minutes * 60_000L)
            minutes == -1 -> sleepAtEndOfSong = true
        }
    }

    // ---------- Botón de favorito (también sale en Android Auto) ----------

    private fun refreshButtons() {
        if (!::session.isInitialized) return
        val id = player.currentMediaItem?.mediaId
        val fav = id != null && MusicRepo.isFavorite(id)
        val button = CommandButton.Builder(
            if (fav) CommandButton.ICON_HEART_FILLED else CommandButton.ICON_HEART_UNFILLED
        )
            .setDisplayName(if (fav) "Quitar de la guarida" else "Guardar en la guarida")
            .setSessionCommand(FAV_COMMAND)
            .build()
        session.setMediaButtonPreferences(ImmutableList.of(button))
    }

    // ---------- Biblioteca para Android Auto ----------

    private inner class LibraryCallback : MediaLibrarySession.Callback {

        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult {
            val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS
                .buildUpon()
                .add(FAV_COMMAND)
                .add(SLEEP_COMMAND)
                .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(commands)
                .build()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> {
            if (customCommand.customAction == FAV_COMMAND.customAction) {
                player.currentMediaItem?.let { MusicRepo.toggleFavorite(Song.fromMediaItem(it)) }
                refreshButtons()
                return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }
            if (customCommand.customAction == SLEEP_COMMAND.customAction) {
                setSleep(args.getInt("min", 0))
                return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }
            return super.onCustomCommand(session, controller, customCommand, args)
        }

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val extras = Bundle().apply {
                putInt(
                    MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE,
                    MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM,
                )
                putInt(
                    MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE,
                    MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM,
                )
            }
            val root = folder(ROOT, "MambaMusic", null)
            val rootParams = LibraryParams.Builder().setExtras(extras).build()
            return Futures.immediateFuture(LibraryResult.ofItem(root, rootParams))
        }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String,
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val song = MusicRepo.cachedSong(mediaId)
                ?: return Futures.immediateFuture(LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE))
            return Futures.immediateFuture(LibraryResult.ofItem(song.toMediaItem(), null))
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            return when {
                parentId == ROOT -> ok(
                    listOf(
                        folder(SELVA, "🌴 Selva", "Lo más sonado"),
                        folder(GUARIDA, "🐍 Tu guarida", "Favoritos"),
                        folder(MIXES, "✨ Mixes para ti", "Armados con lo que escuchas"),
                        folder(PLAYLISTS, "📃 Tus playlists", null),
                        folder(DESCARGAS, "📥 Descargas", "Sin internet"),
                        folder(HUELLAS, "🐾 Huellas", "Escuchado recientemente"),
                        folder(MANADAS, "🎵 Géneros", "Reggaetón, salsa, trap y más"),
                        folder(CRISTIANA, "✝️ Música cristiana", "Adoración, alabanzas y urbano cristiano"),
                    )
                )
                parentId == GUARIDA -> ok(songs(MusicRepo.favorites.value))
                parentId == DESCARGAS -> ok(songs(Downloads.done.value))
                parentId == PLAYLISTS -> ok(
                    com.mambamusic.app.data.Library.playlists.value.map {
                        folder("$PLAYLIST_PREFIX${it.id}", "📃 ${it.name}", "${it.songs.size} canciones")
                    }
                )
                parentId.startsWith(PLAYLIST_PREFIX) ->
                    ok(songs(com.mambamusic.app.data.Library.get(parentId.removePrefix(PLAYLIST_PREFIX))?.songs.orEmpty()))
                parentId == MIXES -> ok(
                    com.mambamusic.app.data.Library.mixes.value.map { folder("$MIX_PREFIX${it.key}", "${it.emoji} ${it.title}", it.subtitle) }
                )
                parentId.startsWith(MIX_PREFIX) ->
                    async { songs(com.mambamusic.app.data.Library.mixSongs(parentId.removePrefix(MIX_PREFIX))) }
                parentId == HUELLAS -> ok(songs(MusicRepo.recents.value))
                parentId == MANADAS -> ok(
                    Manadas.genres.map { folder("$MANADA_PREFIX${it.key}", "${it.emoji} ${it.genre}", it.desc) }
                )
                parentId == CRISTIANA -> ok(
                    Manadas.christian.map { folder("$MANADA_PREFIX${it.key}", "${it.emoji} ${it.genre}", it.desc) }
                )
                parentId == SELVA -> async { songs(MusicRepo.search("top hits latino 2026")) }
                parentId.startsWith(MANADA_PREFIX) ->
                    async { songs(MusicRepo.manada(parentId.removePrefix(MANADA_PREFIX))) }
                else -> Futures.immediateFuture(LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE))
            }
        }

        override fun onSearch(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<Void>> {
            executor.execute {
                val results = runCatching { MusicRepo.search(query) }.getOrDefault(emptyList())
                searchResults[query] = results
                results.forEach { parentOf[it.id] = results }
                session.notifySearchResultChanged(browser, query, results.size, params)
            }
            return Futures.immediateFuture(LibraryResult.ofVoid())
        }

        override fun onGetSearchResult(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            searchResults[query]?.let { return ok(songs(it)) }
            return async {
                val results = MusicRepo.search(query)
                results.forEach { parentOf[it.id] = results }
                songs(results)
            }
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> =
            executor.submit<MutableList<MediaItem>> { resolveItems(mediaItems).toMutableList() }

        override fun onSetMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
            startIndex: Int,
            startPositionMs: Long,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> =
            executor.submit<MediaSession.MediaItemsWithStartPosition> {
                val resolved = resolveItems(mediaItems)
                // Android Auto manda una sola canción: se toca la lista entera desde ahí.
                if (resolved.size == 1) {
                    val id = resolved[0].mediaId
                    val list = parentOf[id]
                    if (list != null && list.size > 1) {
                        val index = list.indexOfFirst { it.id == id }.coerceAtLeast(0)
                        return@submit MediaSession.MediaItemsWithStartPosition(
                            list.map { it.toMediaItem() }, index, startPositionMs,
                        )
                    }
                }
                MediaSession.MediaItemsWithStartPosition(resolved, startIndex, startPositionMs)
            }

        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val recents = MusicRepo.recents.value
            return Futures.immediateFuture(
                MediaSession.MediaItemsWithStartPosition(
                    recents.map { it.toMediaItem() }, 0, C.TIME_UNSET,
                )
            )
        }
    }

    /** Completa las canciones que llegan de otros controles (Android Auto, voz…). */
    private fun resolveItems(items: List<MediaItem>): List<MediaItem> {
        val out = mutableListOf<MediaItem>()
        for (item in items) {
            val voiceQuery = item.requestMetadata.searchQuery
            if (item.mediaId.isBlank() && !voiceQuery.isNullOrBlank()) {
                // "Ok Google, pon Bad Bunny en MambaMusic"
                val results = runCatching { MusicRepo.search(voiceQuery) }.getOrDefault(emptyList())
                results.forEach { parentOf[it.id] = results }
                out += results.map { it.toMediaItem() }
                continue
            }
            if (item.mediaId.isBlank()) continue
            val song = MusicRepo.cachedSong(item.mediaId)
            out += when {
                song != null -> song.toMediaItem()
                item.mediaMetadata.title != null -> item.buildUpon()
                    .setUri(Uri.parse("mamba://yt/${item.mediaId}"))
                    .build()
                else -> Song(item.mediaId, "", "", "").toMediaItem()
            }
        }
        return out
    }

    private fun songs(list: List<Song>): List<MediaItem> {
        list.forEach { if (!parentOf.containsKey(it.id)) parentOf[it.id] = list }
        return list.map { it.toMediaItem() }
    }

    private fun ok(items: List<MediaItem>): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> =
        Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.copyOf(items), null))

    private fun async(block: () -> List<MediaItem>): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> =
        executor.submit<LibraryResult<ImmutableList<MediaItem>>> {
            try {
                LibraryResult.ofItemList(ImmutableList.copyOf(block()), null)
            } catch (e: Exception) {
                LibraryResult.ofError(LibraryResult.RESULT_ERROR_IO)
            }
        }

    private fun folder(id: String, title: String, subtitle: String?): MediaItem =
        MediaItem.Builder()
            .setMediaId(id)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setSubtitle(subtitle)
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                    .build()
            )
            .build()

    companion object {
        private const val ROOT = "root"
        private const val SELVA = "selva"
        private const val GUARIDA = "guarida"
        private const val HUELLAS = "huellas"
        private const val MANADAS = "manadas"
        private const val CRISTIANA = "cristiana"
        private const val MIXES = "mixes"
        private const val PLAYLISTS = "playlists"
        private const val DESCARGAS = "descargas"
        private const val PLAYLIST_PREFIX = "playlist:"
        private const val MIX_PREFIX = "mix:"
        private const val MANADA_PREFIX = "manada:"
        val FAV_COMMAND = SessionCommand("mamba.FAV", Bundle.EMPTY)
        val SLEEP_COMMAND = SessionCommand("mamba.SLEEP", Bundle.EMPTY)
    }
}

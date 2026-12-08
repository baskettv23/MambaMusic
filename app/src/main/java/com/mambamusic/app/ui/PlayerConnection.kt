package com.mambamusic.app.ui

import android.content.ComponentName
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import android.os.Bundle
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.mambamusic.app.data.Song
import com.mambamusic.app.playback.PlaybackService

/** Une la pantalla con el servicio de música. */
class PlayerConnection {
    var controller: MediaController? by mutableStateOf(null)
        private set
    var current: Song? by mutableStateOf(null)
        private set
    var isPlaying by mutableStateOf(false)
        private set
    var isBuffering by mutableStateOf(false)
        private set
    var position by mutableLongStateOf(0L)
        private set
    var duration by mutableLongStateOf(0L)
        private set
    var shuffle by mutableStateOf(false)
        private set
    var repeatMode by mutableStateOf(Player.REPEAT_MODE_OFF)
        private set
    var failed by mutableStateOf(false)
    var queue by mutableStateOf<List<Song>>(emptyList())
        private set
    var queueIndex by mutableStateOf(0)
        private set
    /** De dónde salió la lista que suena (manada, búsqueda, guarida…). */
    var source by mutableStateOf("MambaMusic")

    /** Hora (ms) en que se apaga la música; -1 = al terminar la canción; 0 = sin temporizador. */
    var sleepAt by mutableLongStateOf(0L)
        private set

    fun setSleep(minutes: Int) {
        val c = controller ?: return
        c.sendCustomCommand(PlaybackService.SLEEP_COMMAND, Bundle().apply { putInt("min", minutes) })
        sleepAt = when {
            minutes > 0 -> System.currentTimeMillis() + minutes * 60_000L
            minutes == -1 -> -1L
            else -> 0L
        }
    }

    private var future: ListenableFuture<MediaController>? = null

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = sync(player)
        override fun onPlayerError(e: androidx.media3.common.PlaybackException) {
            failed = true
        }
    }

    fun connect(context: Context) {
        if (future != null) return
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val f = MediaController.Builder(context, token).buildAsync()
        future = f
        f.addListener({
            runCatching { f.get() }.getOrNull()?.let { c ->
                controller = c
                c.addListener(listener)
                sync(c)
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun disconnect() {
        controller?.removeListener(listener)
        future?.let { MediaController.releaseFuture(it) }
        future = null
        controller = null
    }

    fun tick() {
        if (sleepAt > 0 && System.currentTimeMillis() > sleepAt) sleepAt = 0
        controller?.let {
            position = it.currentPosition.coerceAtLeast(0)
            val d = it.duration
            duration = if (d == C.TIME_UNSET) 0 else d
        }
    }

    private fun sync(p: Player) {
        val before = current?.id
        current = p.currentMediaItem?.let { Song.fromMediaItem(it) }
        isPlaying = p.isPlaying
        isBuffering = p.playbackState == Player.STATE_BUFFERING
        shuffle = p.shuffleModeEnabled
        repeatMode = p.repeatMode
        val count = p.mediaItemCount
        val newQueue = (0 until minOf(count, 300)).map { Song.fromMediaItem(p.getMediaItemAt(it)) }
        if (newQueue.map { it.id } != queue.map { it.id }) queue = newQueue
        queueIndex = p.currentMediaItemIndex
        if (current?.id != before && p.playbackState != Player.STATE_IDLE) failed = false
        tick()
    }

    fun playList(songs: List<Song>, index: Int, from: String? = null) {
        val c = controller ?: return
        failed = false
        if (from != null) source = from
        c.setMediaItems(songs.map(Song::toMediaItem), index, 0L)
        c.prepare()
        c.play()
    }

    fun playNext(song: Song) {
        val c = controller ?: return
        val item: MediaItem = song.toMediaItem()
        if (c.mediaItemCount == 0) playList(listOf(song), 0)
        else c.addMediaItem(c.currentMediaItemIndex + 1, item)
    }

    fun toggle() {
        val c = controller ?: return
        if (c.isPlaying) c.pause() else {
            if (c.playbackState == Player.STATE_IDLE) c.prepare()
            c.play()
        }
    }

    fun playAt(index: Int) {
        val c = controller ?: return
        c.seekToDefaultPosition(index)
        c.play()
    }

    fun next() = controller?.seekToNext()
    fun previous() = controller?.seekToPrevious()
    fun seekTo(ms: Long) = controller?.seekTo(ms)
    fun toggleShuffle() = controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled }
    fun cycleRepeat() = controller?.let {
        it.repeatMode = when (it.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }
}

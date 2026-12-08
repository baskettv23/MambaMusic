package com.mambamusic.app.data

import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import org.json.JSONObject

/** Una canción de YouTube Music. */
data class Song(
    val id: String,
    val title: String,
    val artist: String,
    val thumb: String,
    val durationSec: Long = 0,
) {
    val uri: Uri get() = Uri.parse("mamba://yt/$id")

    fun toMediaItem(): MediaItem = MediaItem.Builder()
        .setMediaId(id)
        .setUri(uri)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist)
                .setDisplayTitle(title)
                .setSubtitle(artist)
                .setArtworkUri(if (thumb.isNotBlank()) Uri.parse(thumb) else null)
                .setDurationMs(if (durationSec > 0) durationSec * 1000 else null)
                .setIsPlayable(true)
                .setIsBrowsable(false)
                .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                .setExtras(Bundle().apply { putLong("dur", durationSec) })
                .build()
        )
        .build()

    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("t", title).put("a", artist).put("th", thumb).put("d", durationSec)

    companion object {
        fun fromJson(o: JSONObject) = Song(
            id = o.getString("id"),
            title = o.optString("t"),
            artist = o.optString("a"),
            thumb = o.optString("th"),
            durationSec = o.optLong("d"),
        )

        fun fromMediaItem(item: MediaItem): Song {
            val m = item.mediaMetadata
            return Song(
                id = item.mediaId,
                title = (m.title ?: m.displayTitle ?: "").toString(),
                artist = (m.artist ?: m.subtitle ?: "").toString(),
                thumb = m.artworkUri?.toString() ?: "",
                durationSec = m.extras?.getLong("dur") ?: ((m.durationMs ?: 0L) / 1000),
            )
        }
    }
}

fun formatDuration(sec: Long): String {
    if (sec <= 0) return ""
    val m = sec / 60
    val s = sec % 60
    return if (m >= 60) "%d:%02d:%02d".format(m / 60, m % 60, s) else "%d:%02d".format(m, s)
}

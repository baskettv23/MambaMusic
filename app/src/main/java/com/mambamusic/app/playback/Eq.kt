package com.mambamusic.app.playback

import android.media.audiofx.Equalizer
import com.mambamusic.app.data.AppSettings

/** Ecualizador del sistema enganchado al reproductor. */
object Eq {
    private var eq: Equalizer? = null
    var bandCount = 0; private set
    var minLevel = -1500; private set
    var maxLevel = 1500; private set
    var frequencies: List<Int> = emptyList(); private set
    var presets: List<String> = emptyList(); private set
    val available: Boolean get() = eq != null

    @Synchronized
    fun attach(sessionId: Int, settings: AppSettings) {
        release()
        if (sessionId == 0) return
        eq = runCatching { Equalizer(0, sessionId) }.getOrNull()
        val e = eq ?: return
        bandCount = e.numberOfBands.toInt()
        val range = e.bandLevelRange
        minLevel = range[0].toInt()
        maxLevel = range[1].toInt()
        frequencies = (0 until bandCount).map { e.getCenterFreq(it.toShort()) / 1000 }
        presets = (0 until e.numberOfPresets.toInt()).map { e.getPresetName(it.toShort()) }
        apply(settings)
    }

    @Synchronized
    fun apply(s: AppSettings) {
        val e = eq ?: return
        runCatching {
            if (s.eqPreset >= 0 && s.eqPreset < presets.size) {
                e.usePreset(s.eqPreset.toShort())
            } else {
                levelsFrom(s).forEachIndexed { i, l -> e.setBandLevel(i.toShort(), l.toShort()) }
            }
            e.setEnabled(s.eqEnabled)
        }
    }

    /** Niveles actuales de cada banda (en milibelios). */
    @Synchronized
    fun currentLevels(): List<Int> {
        val e = eq ?: return emptyList()
        return (0 until bandCount).map { runCatching { e.getBandLevel(it.toShort()).toInt() }.getOrDefault(0) }
    }

    fun levelsFrom(s: AppSettings): List<Int> {
        val saved = s.eqLevels.split(",").mapNotNull { it.trim().toIntOrNull() }
        return if (saved.size == bandCount) saved else List(bandCount) { 0 }
    }

    @Synchronized
    fun release() {
        runCatching { eq?.release() }
        eq = null
    }
}

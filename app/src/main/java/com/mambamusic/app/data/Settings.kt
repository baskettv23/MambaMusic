package com.mambamusic.app.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class AppSettings(
    val dark: Boolean = true,
    val accent: Long = DEFAULT_ACCENT,
    val lang: String = "es",
    val normalize: Boolean = true,
    val skipNoMusic: Boolean = true,
    val autoUpdate: Boolean = true,
    val autoRadio: Boolean = true,
    val artColors: Boolean = true,
    val eqEnabled: Boolean = false,
    val eqPreset: Int = -1,
    val eqLevels: String = "",
)

const val DEFAULT_ACCENT = 0xFF3CEB7E

/** Ajustes guardados en el teléfono. */
object Settings {
    private lateinit var prefs: SharedPreferences
    private val _state = MutableStateFlow(AppSettings())
    val state: StateFlow<AppSettings> = _state
    val now: AppSettings get() = _state.value

    fun init(context: Context) {
        if (::prefs.isInitialized) return
        prefs = context.applicationContext.getSharedPreferences("ajustes", Context.MODE_PRIVATE)
        _state.value = AppSettings(
            dark = prefs.getBoolean("dark", true),
            accent = prefs.getLong("accent", DEFAULT_ACCENT),
            lang = prefs.getString("lang", "es") ?: "es",
            normalize = prefs.getBoolean("normalize", true),
            skipNoMusic = prefs.getBoolean("skipNoMusic", true),
            autoUpdate = prefs.getBoolean("autoUpdate", true),
            autoRadio = prefs.getBoolean("autoRadio", true),
            artColors = prefs.getBoolean("artColors", true),
            eqEnabled = prefs.getBoolean("eqEnabled", false),
            eqPreset = prefs.getInt("eqPreset", -1),
            eqLevels = prefs.getString("eqLevels", "") ?: "",
        )
    }

    fun update(change: (AppSettings) -> AppSettings) {
        val s = change(_state.value)
        _state.value = s
        prefs.edit()
            .putBoolean("dark", s.dark)
            .putLong("accent", s.accent)
            .putString("lang", s.lang)
            .putBoolean("normalize", s.normalize)
            .putBoolean("skipNoMusic", s.skipNoMusic)
            .putBoolean("autoUpdate", s.autoUpdate)
            .putBoolean("autoRadio", s.autoRadio)
            .putBoolean("artColors", s.artColors)
            .putBoolean("eqEnabled", s.eqEnabled)
            .putInt("eqPreset", s.eqPreset)
            .putString("eqLevels", s.eqLevels)
            .apply()
    }
}

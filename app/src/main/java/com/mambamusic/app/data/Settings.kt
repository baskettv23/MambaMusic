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
            .apply()
    }
}

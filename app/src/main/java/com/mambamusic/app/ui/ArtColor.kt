package com.mambamusic.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.drawable.toBitmap
import androidx.palette.graphics.Palette
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

private val artColorCache = ConcurrentHashMap<String, Int>()

/** Color principal de la carátula (como el "Material You" de VIVI Music). */
@Composable
fun rememberArtColor(url: String?, fallback: Color, enabled: Boolean): Color {
    val context = LocalContext.current
    var color by remember(url) { mutableStateOf(url?.let { artColorCache[it] }?.let { Color(it) }) }
    LaunchedEffect(url, enabled) {
        if (!enabled || url.isNullOrBlank() || color != null) return@LaunchedEffect
        val argb = withContext(Dispatchers.IO) {
            runCatching {
                val req = ImageRequest.Builder(context).data(url).allowHardware(false).size(160).build()
                val result = context.imageLoader.execute(req) as? SuccessResult ?: return@runCatching null
                val bmp = result.drawable.toBitmap()
                val p = Palette.from(bmp).generate()
                val swatch = p.vibrantSwatch ?: p.lightVibrantSwatch ?: p.dominantSwatch ?: p.mutedSwatch
                swatch?.rgb
            }.getOrNull()
        }
        if (argb != null) {
            artColorCache[url] = argb
            color = Color(argb)
        }
    }
    return if (enabled) color ?: fallback else fallback
}

package com.mambamusic.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.palette.graphics.Palette
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private val paletteCache = ConcurrentHashMap<String, List<Int>>()

/** Varios colores vivos sacados de la carátula (para el fondo y el ecualizador). */
@Composable
fun rememberArtColors(url: String?, fallback: Color, enabled: Boolean): List<Color> {
    val context = LocalContext.current
    val default = remember(fallback) { vividFrom(fallback) }
    var colors by remember(url) { mutableStateOf(url?.let { paletteCache[it] }?.map { Color(it) }) }
    LaunchedEffect(url, enabled) {
        if (!enabled || url.isNullOrBlank() || colors != null) return@LaunchedEffect
        val list = withContext(Dispatchers.IO) {
            runCatching {
                val req = ImageRequest.Builder(context).data(url).allowHardware(false).size(160).build()
                val result = context.imageLoader.execute(req) as? SuccessResult ?: return@runCatching null
                val p = Palette.from(result.drawable.toBitmap()).maximumColorCount(16).generate()
                listOfNotNull(
                    p.vibrantSwatch, p.lightVibrantSwatch, p.darkVibrantSwatch,
                    p.mutedSwatch, p.lightMutedSwatch, p.dominantSwatch,
                ).map { it.rgb }.distinct()
            }.getOrNull()
        }
        if (!list.isNullOrEmpty()) {
            val vivid = boost(list.map { Color(it) })
            paletteCache[url] = vivid.map { it.toArgb() }
            colors = vivid
        }
    }
    return if (enabled) colors ?: default else default
}

/** Sube la saturación y completa hasta 4 colores para que siempre se vea llamativo. */
private fun boost(colors: List<Color>): List<Color> {
    val out = colors.map { c ->
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(c.toArgb(), hsv)
        Color.hsv(hsv[0], (hsv[1] * 1.35f).coerceIn(0.55f, 1f), hsv[2].coerceIn(0.65f, 1f))
    }.toMutableList()
    val base = out.first()
    var hueShift = 40f
    while (out.size < 4) {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(base.toArgb(), hsv)
        out += Color.hsv((hsv[0] + hueShift) % 360f, 0.8f, 0.95f)
        hueShift += 70f
    }
    return out.take(5)
}

private fun vividFrom(c: Color): List<Color> = boost(listOf(c))

/**
 * Fondo vivo: manchas de colores que se mueven despacio y laten con la música,
 * como un ambiente de discoteca.
 */
@Composable
fun AnimatedColorBackground(colors: List<Color>, playing: Boolean, base: Color, content: @Composable BoxScope.() -> Unit) {
    val t = rememberInfiniteTransition(label = "fondo")
    val phase by t.animateFloat(
        0f, (2 * PI).toFloat(),
        infiniteRepeatable(tween(14000, easing = LinearEasing)), label = "fase",
    )
    val pulse by t.animateFloat(
        0.85f, if (playing) 1.15f else 0.9f,
        infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "pulso",
    )
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize().blur(70.dp)) {
            drawRect(base)
            val w = size.width
            val h = size.height
            colors.take(4).forEachIndexed { i, c ->
                val a = phase + i * (PI / 2).toFloat()
                val cx = w * (0.5f + 0.35f * cos(a * (if (i % 2 == 0) 1f else -0.8f)))
                val cy = h * (0.28f + 0.22f * sin(a * 0.9f + i))
                val r = w * (0.55f + 0.08f * i) * (if (i == 0) pulse else 1f)
                drawCircle(
                    Brush.radialGradient(listOf(c.copy(alpha = 0.85f), c.copy(alpha = 0f)), Offset(cx, cy), r),
                    radius = r, center = Offset(cx, cy),
                )
            }
            // Oscurece hacia abajo para que se lean los controles.
            drawRect(Brush.verticalGradient(0.35f to Color.Transparent, 1f to base.copy(alpha = 0.92f)))
        }
        content()
    }
}

/**
 * Ecualizador de colores: barras que saltan con la música, con los colores de la carátula
 * y un reflejo abajo.
 */
@Composable
fun ColorEqualizer(colors: List<Color>, playing: Boolean, modifier: Modifier = Modifier, bars: Int = 32) {
    val heights = remember { FloatArray(bars) { 0.08f } }
    val targets = remember { FloatArray(bars) { 0.08f } }
    var tick by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(playing) {
        var last = 0L
        var beat = 0
        while (true) {
            withFrameNanos { now ->
                if (now - last > 110_000_000L) {
                    last = now
                    beat++
                    val kick = if (playing && beat % 4 == 0) 0.25f else 0f
                    for (i in 0 until bars) {
                        // Graves más altos a la izquierda, como un ecualizador real.
                        val shape = 1f - (i.toFloat() / bars) * 0.45f
                        targets[i] = if (playing) {
                            (Random.nextFloat() * 0.75f * shape + 0.12f + kick * shape).coerceIn(0.06f, 1f)
                        } else 0.06f
                    }
                }
                for (i in 0 until bars) heights[i] += (targets[i] - heights[i]) * 0.22f
                tick = now.toFloat()
            }
        }
    }
    val gradient = if (colors.size >= 2) colors + colors.first() else listOf(colors.first(), colors.first())
    Canvas(modifier) {
        if (tick < 0f) return@Canvas
        val gap = size.width / bars * 0.28f
        val barW = (size.width - gap * (bars - 1)) / bars
        val mid = size.height * 0.78f
        for (i in 0 until bars) {
            val x = i * (barW + gap)
            val c = sample(gradient, i / (bars - 1f))
            val hgt = heights[i] * mid
            drawBar(c, x, mid - hgt, barW, hgt, 1f)
            // Reflejo
            drawBar(c, x, mid + 3f, barW, hgt * 0.28f, 0.22f)
        }
    }
}

private fun DrawScope.drawBar(c: Color, x: Float, y: Float, w: Float, h: Float, alpha: Float) {
    drawRoundRect(
        Brush.verticalGradient(listOf(lerp(c, Color.White, 0.35f).copy(alpha = alpha), c.copy(alpha = alpha * 0.8f)), y, y + h),
        topLeft = Offset(x, y), size = Size(w, h), cornerRadius = CornerRadius(w / 2, w / 2),
    )
}

private fun sample(colors: List<Color>, f: Float): Color {
    val pos = f.coerceIn(0f, 1f) * (colors.size - 1)
    val i = pos.toInt().coerceAtMost(colors.size - 2)
    return lerp(colors[i], colors[i + 1], pos - i)
}

/** Barra de progreso con degradado de colores y una bolita que brilla. */
@Composable
fun GradientSeekBar(
    progress: Float,
    colors: List<Color>,
    track: Color,
    modifier: Modifier = Modifier,
    onSeek: (Float) -> Unit,
) {
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }
    val seek by rememberUpdatedState(onSeek)
    val value = if (dragging) dragValue else progress.coerceIn(0f, 1f)
    val gradient = if (colors.size >= 2) colors else listOf(colors.first(), colors.first())
    Canvas(
        modifier
            .pointerInput(Unit) {
                detectTapGestures { o -> seek((o.x / size.width).coerceIn(0f, 1f)) }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { o -> dragging = true; dragValue = (o.x / size.width).coerceIn(0f, 1f) },
                    onDragEnd = { seek(dragValue); dragging = false },
                    onDragCancel = { dragging = false },
                    onHorizontalDrag = { change, _ -> dragValue = (change.position.x / size.width).coerceIn(0f, 1f) },
                )
            },
    ) {
        val h = size.height * 0.22f
        val y = (size.height - h) / 2
        drawRoundRect(track, Offset(0f, y), Size(size.width, h), CornerRadius(h, h))
        val filled = size.width * value
        if (filled > 0f) {
            drawRoundRect(
                Brush.horizontalGradient(gradient, 0f, size.width),
                Offset(0f, y), Size(filled, h), CornerRadius(h, h),
            )
        }
        val thumbColor = sample(gradient, value)
        val r = if (dragging) size.height * 0.48f else size.height * 0.36f
        drawCircle(thumbColor.copy(alpha = 0.35f), r * 1.7f, Offset(filled, size.height / 2))
        drawCircle(Color.White, r, Offset(filled, size.height / 2))
        drawCircle(thumbColor, r * 0.55f, Offset(filled, size.height / 2))
    }
}

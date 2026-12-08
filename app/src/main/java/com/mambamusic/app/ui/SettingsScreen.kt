package com.mambamusic.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mambamusic.app.data.Settings
import com.mambamusic.app.data.Updater
import kotlinx.coroutines.launch

/** Menú de ajustes: apariencia, idioma, reproducción y actualizaciones. */
@Composable
fun SettingsScreen(onClose: () -> Unit) {
    val p = LocalPalette.current
    val t = LocalTxt.current
    val s by Settings.state.collectAsState()
    var picker by remember { mutableStateOf(false) }
    var eqOpen by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().background(p.bg).clickable(enabled = false) {}
            .statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Row(Modifier.padding(top = 16.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(t.settings, fontSize = 30.sp, fontWeight = FontWeight.Black, color = p.text, modifier = Modifier.weight(1f))
            IconButton(onClick = onClose) { Icon(Icons.Filled.Close, null, tint = p.text, modifier = Modifier.size(28.dp)) }
        }

        // ---------- Apariencia ----------
        Section(t.appearance)
        Segmented(
            listOf(Icons.Outlined.DarkMode to t.dark, Icons.Outlined.LightMode to t.light),
            selected = if (s.dark) 0 else 1,
        ) { i -> Settings.update { it.copy(dark = i == 0) } }

        Section(t.accent)
        val custom = AccentPresets.none { it == s.accent }
        val circles = AccentPresets.map { it as Long? } + listOf(null)
        circles.chunked(5).forEach { row ->
            Row(Modifier.padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                row.forEach { c ->
                    if (c == null) {
                        ColorDot(
                            brush = if (custom) Brush.linearGradient(listOf(Color(s.accent), Color(s.accent)))
                            else Brush.sweepGradient(listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)),
                            selected = custom,
                            icon = Icons.Filled.Palette,
                        ) { picker = true }
                    } else {
                        ColorDot(Brush.linearGradient(listOf(Color(c), Color(c))), s.accent == c, null) {
                            Settings.update { it.copy(accent = c) }
                        }
                    }
                }
            }
        }

        Row(Modifier.padding(top = 12.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Translate, null, tint = p.muted, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(t.language, color = p.muted, fontSize = 17.sp)
        }
        Segmented(listOf(null to "Español", null to "English"), selected = if (s.lang == "en") 1 else 0) { i ->
            Settings.update { it.copy(lang = if (i == 1) "en" else "es") }
        }

        // ---------- Reproducción ----------
        Section(t.playback)
        ToggleCard(t.normalize, t.normalizeDesc, s.normalize) { v -> Settings.update { it.copy(normalize = v) } }
        Spacer(Modifier.height(12.dp))
        ToggleCard(t.skip, t.skipDesc, s.skipNoMusic) { v -> Settings.update { it.copy(skipNoMusic = v) } }
        Spacer(Modifier.height(12.dp))
        ToggleCard(t.autoRadio, t.autoRadioDesc, s.autoRadio) { v -> Settings.update { it.copy(autoRadio = v) } }
        Spacer(Modifier.height(12.dp))
        ToggleCard(t.artColors, t.artColorsDesc, s.artColors) { v -> Settings.update { it.copy(artColors = v) } }
        Spacer(Modifier.height(12.dp))
        ActionCard("🎚️ ${t.equalizer}", if (s.eqEnabled) "✓ ${t.eqDesc}" else t.eqDesc, null) { eqOpen = true }
        Spacer(Modifier.height(12.dp))
        CacheCard()
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(p.surface).padding(18.dp)) {
            Column {
                Text("🎵 ${t.source}", color = p.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(t.sourceDesc, color = p.muted, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }

        // ---------- Actualizaciones ----------
        Section(t.updates)
        UpdateCard()
        Spacer(Modifier.height(12.dp))
        ToggleCard(t.autoCheck, t.autoCheckDesc, s.autoUpdate) { v -> Settings.update { it.copy(autoUpdate = v) } }

        // ---------- Android Auto ----------
        Section("Android Auto 🚗")
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(p.surface).padding(18.dp)) {
            Text(t.autoTip, color = p.muted, fontSize = 15.sp)
        }

        Row(Modifier.fillMaxWidth().padding(vertical = 28.dp), horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically) {
            LogoBadge(28.dp)
            Text("  MambaMusic ${Updater.currentVersion}", color = p.muted, fontSize = 13.sp)
        }
    }

    if (eqOpen) EqDialog { eqOpen = false }
    if (picker) ColorPicker(Color(s.accent), onDismiss = { picker = false }) { c ->
        Settings.update { it.copy(accent = c.toArgb().toLong() and 0xFFFFFFFFL) }
        picker = false
    }
}

@Composable
private fun Section(text: String) {
    Text(text, color = LocalPalette.current.muted, fontSize = 17.sp, modifier = Modifier.padding(top = 22.dp, bottom = 12.dp))
}

@Composable
private fun Segmented(options: List<Pair<ImageVector?, String>>, selected: Int, onSelect: (Int) -> Unit) {
    val p = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().clip(CircleShape).border(1.dp, p.card, CircleShape).background(p.surface).padding(5.dp),
    ) {
        options.forEachIndexed { i, (icon, label) ->
            val on = i == selected
            Row(
                Modifier.weight(1f).clip(CircleShape).background(if (on) p.elevated else Color.Transparent)
                    .clickable { onSelect(i) }.padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (icon != null) {
                    Icon(icon, null, tint = if (on) p.text else p.muted, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text(label, color = if (on) p.text else p.muted, fontSize = 16.sp,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal)
            }
        }
    }
}

@Composable
private fun ColorDot(brush: Brush, selected: Boolean, icon: ImageVector?, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(
        Modifier.size(48.dp).clip(CircleShape)
            .then(if (selected) Modifier.border(3.dp, p.text, CircleShape) else Modifier)
            .clickable(onClick = onClick)
            .padding(if (selected) 5.dp else 0.dp)
            .clip(CircleShape).background(brush),
        contentAlignment = Alignment.Center,
    ) {
        when {
            selected -> Icon(Icons.Filled.Check, null, tint = Color.Black, modifier = Modifier.size(22.dp))
            icon != null -> Icon(icon, null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun ToggleCard(title: String, desc: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val p = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).border(1.dp, p.card, RoundedCornerShape(18.dp))
            .background(p.surface).clickable { onChange(!checked) }.padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = p.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Text(desc, color = p.muted, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = p.accent,
                checkedThumbColor = Color(0xFF0A0A0A),
                checkedBorderColor = p.accent,
                uncheckedTrackColor = p.card,
                uncheckedThumbColor = p.muted,
                uncheckedBorderColor = p.card,
            ),
        )
    }
}

@Composable
private fun UpdateCard() {
    val p = LocalPalette.current
    val t = LocalTxt.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val status = UpdateUi.status

    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).border(1.dp, p.card, RoundedCornerShape(18.dp))
            .background(p.surface).padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.SystemUpdate, null, tint = p.accent, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("${t.version} ${Updater.currentVersion}", color = p.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                val line = when (status) {
                    UpdateStatus.Checking -> t.checking
                    UpdateStatus.UpToDate -> t.upToDate
                    UpdateStatus.Error -> t.updateError
                    is UpdateStatus.Available -> "${t.newVersion} ${status.info.versionName}"
                    is UpdateStatus.Downloading -> "${t.downloading} ${(status.progress * 100).toInt()}%"
                    is UpdateStatus.Ready -> "${t.newVersion} ${status.info.versionName}"
                    UpdateStatus.Idle -> "github.com/baskettv23/MambaMusic"
                }
                Text(line, color = if (status is UpdateStatus.Available) p.accent else p.muted, fontSize = 14.sp,
                    modifier = Modifier.padding(top = 2.dp))
            }
        }
        if (status is UpdateStatus.Downloading) {
            LinearProgressIndicator(
                progress = { status.progress }, color = p.accent, trackColor = p.card,
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
            )
        }
        if (status is UpdateStatus.Ready && !Updater.canInstall(context)) {
            Text(t.allowInstall, color = p.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp))
        }
        val (label, action) = when (status) {
            is UpdateStatus.Available -> t.install to { scope.launch { UpdateUi.downloadAndInstall(context, status.info) }; Unit }
            is UpdateStatus.Ready -> t.install to { scope.launch { UpdateUi.downloadAndInstall(context, status.info) }; Unit }
            else -> t.checkUpdate to { scope.launch { UpdateUi.check() }; Unit }
        }
        val busy = status is UpdateStatus.Checking || status is UpdateStatus.Downloading
        Box(
            Modifier.padding(top = 14.dp).fillMaxWidth().clip(CircleShape)
                .background(if (busy) p.card else p.accent)
                .clickable(enabled = !busy) { action() }
                .padding(vertical = 13.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (busy) CircularProgressIndicator(color = p.accent, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
            else Text(label, color = p.onAccent, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
    }
}

@Composable
private fun ColorPicker(start: Color, onDismiss: () -> Unit, onPick: (Color) -> Unit) {
    val p = LocalPalette.current
    val t = LocalTxt.current
    val hsv = remember {
        FloatArray(3).also { android.graphics.Color.colorToHSV(start.toArgb(), it) }
    }
    var hue by remember { mutableFloatStateOf(hsv[0]) }
    var value by remember { mutableFloatStateOf(hsv[2].coerceAtLeast(0.4f)) }
    val color = Color.hsv(hue, 0.72f, value)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.surface,
        title = { Text(t.customColor, color = p.text) },
        text = {
            Column {
                Box(Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(16.dp)).background(color))
                Text(t.hue, color = p.muted, modifier = Modifier.padding(top = 16.dp))
                Box(
                    Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(
                        Brush.horizontalGradient((0..6).map { Color.hsv(it * 60f % 360f, 0.72f, 1f) })
                    )
                )
                Slider(
                    value = hue, onValueChange = { hue = it }, valueRange = 0f..359f,
                    colors = SliderDefaults.colors(thumbColor = color, activeTrackColor = Color.Transparent,
                        inactiveTrackColor = Color.Transparent),
                )
                Text(t.brightness, color = p.muted)
                Slider(
                    value = value, onValueChange = { value = it }, valueRange = 0.4f..1f,
                    colors = SliderDefaults.colors(thumbColor = color, activeTrackColor = color, inactiveTrackColor = p.card),
                )
            }
        },
        confirmButton = { TextButton(onClick = { onPick(color) }) { Text(t.ok, color = p.accent, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t.cancel, color = p.muted) } },
    )
}


@Composable
private fun ActionCard(title: String, desc: String, button: String?, onClick: () -> Unit) {
    val p = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).border(1.dp, p.card, RoundedCornerShape(18.dp))
            .background(p.surface).clickable(onClick = onClick).padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = p.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Text(desc, color = p.muted, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
        }
        if (button != null) {
            Box(Modifier.clip(CircleShape).background(p.card).padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(button, color = p.text, fontWeight = FontWeight.Bold)
            }
        } else {
            Text("›", color = p.muted, fontSize = 28.sp)
        }
    }
}

@Composable
private fun CacheCard() {
    val t = LocalTxt.current
    val context = LocalContext.current
    var size by remember { mutableStateOf(-1L) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        size = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { com.mambamusic.app.playback.AudioCache.sizeBytes(context) }.getOrDefault(0L)
        }
    }
    val scope = rememberCoroutineScope()
    val mb = if (size >= 0) " · %.0f MB".format(size / 1048576.0) else ""
    ActionCard("💾 ${t.cacheTitle}$mb", t.cacheDesc, t.clearCache) {
        scope.launch {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { com.mambamusic.app.playback.AudioCache.clear(context) }
            }
            size = 0
        }
    }
}

@Composable
private fun EqDialog(onDismiss: () -> Unit) {
    val p = LocalPalette.current
    val t = LocalTxt.current
    val s by Settings.state.collectAsState()
    val eq = com.mambamusic.app.playback.Eq
    var levels by remember { mutableStateOf(eq.levelsFrom(s).ifEmpty { eq.currentLevels() }) }

    fun save(change: (com.mambamusic.app.data.AppSettings) -> com.mambamusic.app.data.AppSettings) {
        Settings.update(change)
        eq.apply(Settings.now)
        if (Settings.now.eqPreset >= 0) levels = eq.currentLevels()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.surface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("🎚️ ${t.equalizer}", color = p.text, modifier = Modifier.weight(1f))
                Switch(
                    checked = s.eqEnabled,
                    onCheckedChange = { v -> save { it.copy(eqEnabled = v) } },
                    enabled = eq.available,
                    colors = SwitchDefaults.colors(checkedTrackColor = p.accent, checkedThumbColor = Color(0xFF0A0A0A)),
                )
            }
        },
        text = {
            if (!eq.available) {
                Text(t.eqUnavailable, color = p.muted)
            } else Column(Modifier.verticalScroll(rememberScrollState())) {
                val names = listOf(t.custom) + eq.presets
                names.chunked(3).forEachIndexed { row, chunk ->
                    Row(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        chunk.forEachIndexed { j, name ->
                            val index = row * 3 + j - 1 // -1 = personalizado
                            Chip(name, s.eqPreset == index) { save { it.copy(eqPreset = index, eqEnabled = true) } }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                levels.forEachIndexed { i, level ->
                    val f = eq.frequencies.getOrNull(i) ?: 0
                    val label = if (f >= 1000) "${f / 1000} kHz" else "$f Hz"
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(label, color = p.muted, fontSize = 12.sp, modifier = Modifier.width(64.dp))
                        Slider(
                            value = level.toFloat(),
                            onValueChange = { v ->
                                levels = levels.toMutableList().also { it[i] = v.toInt() }
                            },
                            onValueChangeFinished = {
                                save { it.copy(eqPreset = -1, eqEnabled = true, eqLevels = levels.joinToString(",")) }
                            },
                            valueRange = eq.minLevel.toFloat()..eq.maxLevel.toFloat(),
                            colors = SliderDefaults.colors(thumbColor = p.accent, activeTrackColor = p.accent, inactiveTrackColor = p.card),
                            modifier = Modifier.weight(1f),
                        )
                        Text("%+d".format(level / 100), color = p.muted, fontSize = 12.sp, modifier = Modifier.width(32.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(t.ok, color = p.accent, fontWeight = FontWeight.Bold) } },
    )
}

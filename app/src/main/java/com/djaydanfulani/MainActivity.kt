package com.djaydanfulani

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs

private val Navy = Color(0xFF050914)
private val Panel = Color(0xFF0B1425)
private val Panel2 = Color(0xFF101C30)
private val Gold = Color(0xFFFFC928)
private val Blue = Color(0xFF168BFF)
private val Red = Color(0xFFFF304B)
private val Purple = Color(0xFFB83CFF)
private val Green = Color(0xFF19D85B)
private val White = Color(0xFFF5F7FF)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        window.decorView.systemUiVisibility = (
            android.view.View.SYSTEM_UI_FLAG_FULLSCREEN or
            android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        )
        setContent { DJayApp() }
    }

    private fun displayName(uri: Uri): String {
        var name = uri.lastPathSegment ?: "Selected media"
        contentResolver.query(uri, null, null, null, null)?.use { c ->
            val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (i >= 0 && c.moveToFirst()) name = c.getString(i) ?: name
        }
        return name
    }

    @Composable
    private fun DJayApp() {
        val engine = remember { FourDeckAudioEngine(applicationContext) }
        var selectedDeck by remember { mutableStateOf("A") }
        var selectedTab by remember { mutableStateOf("HOME") }
        var master by remember { mutableFloatStateOf(1f) }
        var cross by remember { mutableFloatStateOf(0f) }
        var status by remember { mutableStateOf("Load a track into any deck to start mixing.") }
        val prefs = remember { getSharedPreferences("djay_session", MODE_PRIVATE) }
        val deckUris = remember { mutableStateMapOf<String, Uri>() }
        var performanceMode by remember { mutableStateOf(prefs.getBoolean("performance_mode", false)) }
        val previewPlayer = remember { ExoPlayer.Builder(applicationContext).build() }
        var previewPlaying by remember { mutableStateOf(false) }

        DisposableEffect(engine, previewPlayer) {
            onDispose { engine.release(); previewPlayer.release() }
        }
        LaunchedEffect(engine, performanceMode) {
            listOf("A", "B", "C", "D").forEach { deck ->
                val saved = prefs.getString("uri_$deck", null)
                if (!saved.isNullOrBlank()) {
                    val uri = Uri.parse(saved)
                    deckUris[deck] = uri
                    engine.load(deck, uri, prefs.getString("title_$deck", "Restored track") ?: "Restored track", prefs.getBoolean("video_$deck", false))
                }
            }
            selectedDeck = prefs.getString("selected_deck", "A") ?: "A"
            while (true) {
                engine.refreshPositions()
                delay(if (performanceMode) 500L else 200L)
            }
        }

        val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                val name = displayName(uri)
                deckUris[selectedDeck] = uri
                prefs.edit().putString("uri_$selectedDeck", uri.toString()).putString("title_$selectedDeck", name).putBoolean("video_$selectedDeck", false).putString("selected_deck", selectedDeck).apply()
                engine.load(selectedDeck, uri, name, false)
                status = "$name loaded into Deck $selectedDeck • Session auto-saved"
            }
        }
        val spectrumPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                val started = engine.startVisualizer(selectedDeck)
                status = if (started) "Live audio spectrum enabled for Deck $selectedDeck" else "Spectrum unavailable until a track is loaded"
            } else status = "Microphone permission is needed for live spectrum capture"
        }
        val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                val name = displayName(uri)
                deckUris[selectedDeck] = uri
                prefs.edit().putString("uri_$selectedDeck", uri.toString()).putString("title_$selectedDeck", name).putBoolean("video_$selectedDeck", true).putString("selected_deck", selectedDeck).apply()
                engine.load(selectedDeck, uri, name, true)
                status = "Video $name loaded into Deck $selectedDeck • Session auto-saved"
            }
        }

        MaterialTheme(colorScheme = darkColorScheme(primary = Gold, background = Navy, surface = Panel, onPrimary = Color.Black, onBackground = White, onSurface = White)) {
            Column(Modifier.fillMaxSize().background(Navy).padding(horizontal = 5.dp, vertical = 3.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                // Branded masthead
                Row(Modifier.fillMaxWidth().weight(0.78f).clip(RoundedCornerShape(8.dp)).background(
                    androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color(0xFF16052C), Color(0xFF061A42), Color(0xFF100522)))
                ).border(1.dp, Gold.copy(.65f), RoundedCornerShape(8.dp)).padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("♛", color = Gold, fontSize = 18.sp, lineHeight = 16.sp)
                        Text("◉ DJAY", color = White, fontSize = 14.sp, fontWeight = FontWeight.Black)
                        Text("DAN FULANI ★★★", color = Gold, fontSize = 7.sp, fontWeight = FontWeight.Bold)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("DJAY DAN FULANI", color = Gold, fontSize = 26.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                        Text("MIX  •  PLAY  •  ENJOY", color = Color(0xFFFFE66D), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("The Ultimate", color = White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text("DJ Mix App", color = Gold, fontSize = 16.sp, fontWeight = FontWeight.Black)
                        Text("for Android", color = White, fontSize = 10.sp)
                    }
                }

                // Full navigation row
                Row(Modifier.fillMaxWidth().weight(.42f).clip(RoundedCornerShape(7.dp)).background(Color(0xFF10182A)).padding(horizontal = 3.dp),
                    horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    listOf("⌂  HOME", "♫  LIBRARY", "▣  VIDEO", "★  EFFECTS", "▦  SAMPLER", "◉  RECORDER", "⚙  SETTINGS").forEach { tab ->
                        TextButton(onClick = { selectedTab = tab.substringAfter("  "); status = "${tab.substringAfter("  ")} section selected" }, contentPadding = PaddingValues(horizontal = 7.dp, vertical = 0.dp),
                            colors = ButtonDefaults.textButtonColors(containerColor = if (selectedTab == tab.substringAfter("  ")) Color(0xFF0759D5) else Color.Transparent, contentColor = White)) {
                            Text(tab, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                    Button(onClick = { status = "Upgrade options are not connected in this offline build." },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 1.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Color.Black)) {
                        Text("♛ UPGRADE", fontSize = 9.sp, fontWeight = FontWeight.Black)
                    }
                    TextButton(onClick = {
                        performanceMode = !performanceMode
                        prefs.edit().putBoolean("performance_mode", performanceMode).apply()
                        status = if (performanceMode) "Performance mode ON • reduced UI refresh for lower battery/RAM use" else "Performance mode OFF • full refresh enabled"
                    }, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)) {
                        Text(if (performanceMode) "⚡ ECO" else "⚡ FULL", color = if (performanceMode) Green else Gold, fontSize = 8.sp, fontWeight = FontWeight.Black)
                    }
                    TextButton(onClick = { status = "More workstation options" }, contentPadding = PaddingValues(horizontal = 3.dp, vertical = 0.dp)) {
                        Text("⋮", color = White, fontSize = 19.sp, fontWeight = FontWeight.Black)
                    }
                }

                // Main four-deck workstation with central mixer
                Row(Modifier.fillMaxWidth().weight(3.35f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        DeckPanel("A", Blue, engine.states["A"] ?: DeckPlaybackState(), Modifier.weight(1f),
                            { selectedDeck = "A"; audioPicker.launch(arrayOf("audio/*")) },
                            { selectedDeck = "A"; videoPicker.launch(arrayOf("video/*")) },
                            { engine.togglePlayback("A") }, { engine.stop("A") },
                            { f, duration -> engine.seek("A", (f*duration).toLong()) },
                            { value -> engine.setPitch("A", value) },
                            { engine.setCue("A") }, { engine.returnToCue("A") },
                            { engine.toggleLoop("A") }, { slot -> engine.setOrTriggerHotCue("A", slot) }, { delta -> engine.nudge("A", delta) }, { engine.toggleReverb("A") },
                            { engine.syncToMaster("A") }, { engine.setMasterDeck("A") })
                        DeckPanel("C", Purple, engine.states["C"] ?: DeckPlaybackState(), Modifier.weight(1f),
                            { selectedDeck = "C"; audioPicker.launch(arrayOf("audio/*")) },
                            { selectedDeck = "C"; videoPicker.launch(arrayOf("video/*")) },
                            { engine.togglePlayback("C") }, { engine.stop("C") },
                            { f, duration -> engine.seek("C", (f*duration).toLong()) },
                            { value -> engine.setPitch("C", value) },
                            { engine.setCue("C") }, { engine.returnToCue("C") },
                            { engine.toggleLoop("C") }, { slot -> engine.setOrTriggerHotCue("C", slot) }, { delta -> engine.nudge("C", delta) }, { engine.toggleReverb("C") },
                            { engine.syncToMaster("C") }, { engine.setMasterDeck("C") })
                    }
                    MixerPanel(
                        Modifier.weight(.38f).fillMaxHeight(),
                        master, { master = it; engine.setMasterGain(it) },
                        cross, { cross = it; engine.setCrossfader(it) },
                        onGain = { deck, value -> engine.setChannelGain(deck, value) },
                        onEq = { deck, band, value -> engine.setEq(deck, band, value) },
                        onFilter = { deck, value -> engine.setFilter(deck, value) }
                    )
                    Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        DeckPanel("B", Red, engine.states["B"] ?: DeckPlaybackState(), Modifier.weight(1f),
                            { selectedDeck = "B"; audioPicker.launch(arrayOf("audio/*")) },
                            { selectedDeck = "B"; videoPicker.launch(arrayOf("video/*")) },
                            { engine.togglePlayback("B") }, { engine.stop("B") },
                            { f, duration -> engine.seek("B", (f*duration).toLong()) },
                            { value -> engine.setPitch("B", value) },
                            { engine.setCue("B") }, { engine.returnToCue("B") },
                            { engine.toggleLoop("B") }, { slot -> engine.setOrTriggerHotCue("B", slot) }, { delta -> engine.nudge("B", delta) }, { engine.toggleReverb("B") },
                            { engine.syncToMaster("B") }, { engine.setMasterDeck("B") })
                        DeckPanel("D", Green, engine.states["D"] ?: DeckPlaybackState(), Modifier.weight(1f),
                            { selectedDeck = "D"; audioPicker.launch(arrayOf("audio/*")) },
                            { selectedDeck = "D"; videoPicker.launch(arrayOf("video/*")) },
                            { engine.togglePlayback("D") }, { engine.stop("D") },
                            { f, duration -> engine.seek("D", (f*duration).toLong()) },
                            { value -> engine.setPitch("D", value) },
                            { engine.setCue("D") }, { engine.returnToCue("D") },
                            { engine.toggleLoop("D") }, { slot -> engine.setOrTriggerHotCue("D", slot) }, { delta -> engine.nudge("D", delta) }, { engine.toggleReverb("D") },
                            { engine.syncToMaster("D") }, { engine.setMasterDeck("D") })
                    }
                }

                // Lower library / monitor / playlist / action strip
                Row(Modifier.fillMaxWidth().weight(1.48f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Column(Modifier.weight(.78f).fillMaxHeight().clip(RoundedCornerShape(7.dp)).border(1.dp, Blue.copy(.6f), RoundedCornerShape(7.dp)).background(Panel).padding(5.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("My Library", color = White, fontSize = 11.sp, fontWeight = FontWeight.Black)
                        listOf("♫  All Songs", "▣  All Videos", "☷  Playlists", "♥  Favorites", "◷  History").forEachIndexed { i, item ->
                            Text(item, color = if (i == 0) Gold else White, fontSize = 9.sp, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(3.dp)).clickable { selectedTab = item.substringAfter("  "); status = "${item.substringAfter("  ")} library selected" }.background(if (i == 0) Color(0xFF064EBD) else Color.Transparent).padding(3.dp))
                        }
                    }
                    Column(Modifier.weight(2.15f).fillMaxHeight().clip(RoundedCornerShape(7.dp)).border(1.dp, Gold.copy(.55f), RoundedCornerShape(7.dp)).background(Color.Black).padding(4.dp),
                        verticalArrangement = Arrangement.SpaceBetween) {
                        Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(4.dp)).background(Color(0xFF111B2B)), contentAlignment = Alignment.Center) {
                            val monitorState = engine.states[selectedDeck] ?: DeckPlaybackState()
                            if (monitorState.isVideo && monitorState.isReady) {
                                AndroidView(factory = { context -> PlayerView(context).apply { player = engine.player(selectedDeck); useController = false } },
                                    update = { it.player = engine.player(selectedDeck) }, modifier = Modifier.fillMaxSize())
                            } else if (monitorState.artworkBytes != null) {
                                val monitorArt = remember(monitorState.artworkBytes) {
                                    runCatching { BitmapFactory.decodeByteArray(monitorState.artworkBytes, 0, monitorState.artworkBytes!!.size) }.getOrNull()
                                }
                                if (monitorArt != null) {
                                    Image(bitmap = monitorArt.asImageBitmap(), contentDescription = "Selected deck artwork",
                                        modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .20f)))
                                } else {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(Icons.Default.GraphicEq, null, tint = Blue, modifier = Modifier.size(30.dp))
                                        Text("DJAY DAN FULANI • AUDIO MONITOR", color = White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            } else {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Default.GraphicEq, null, tint = Blue, modifier = Modifier.size(30.dp))
                                    Text("VIDEO / MASTER MONITOR", color = White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    Text("Load video to Deck $selectedDeck or audio for artwork display", color = Color.LightGray, fontSize = 8.sp)
                                }
                            }
                            if (monitorState.spectrum.isNotEmpty()) {
                                Canvas(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(34.dp)) {
                                    val count = monitorState.spectrum.size.coerceAtLeast(1)
                                    val step = size.width / count
                                    monitorState.spectrum.forEachIndexed { index, level ->
                                        val h = (level * size.height).coerceAtLeast(2.dp.toPx())
                                        drawLine(Blue.copy(alpha = .9f), androidx.compose.ui.geometry.Offset(index * step + step / 2, size.height),
                                            androidx.compose.ui.geometry.Offset(index * step + step / 2, size.height - h), strokeWidth = (step * .55f).coerceAtLeast(1.dp.toPx()), cap = StrokeCap.Round)
                                    }
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(formatTime(engine.states[selectedDeck]?.positionMs ?: 0L), color = Color.LightGray, fontSize = 7.sp)
                            Slider(value = if ((engine.states[selectedDeck]?.durationMs ?: 0L) > 0L) (engine.states[selectedDeck]?.positionMs ?: 0L).toFloat() / (engine.states[selectedDeck]?.durationMs ?: 1L) else 0f,
                                onValueChange = { val s = engine.states[selectedDeck]; if (s != null) engine.seek(selectedDeck, (it * s.durationMs).toLong()) },
                                enabled = engine.states[selectedDeck]?.isVideo == true && (engine.states[selectedDeck]?.durationMs ?: 0L) > 0L, modifier = Modifier.weight(1f).height(17.dp),
                                colors = SliderDefaults.colors(thumbColor = Blue, activeTrackColor = Blue))
                            Text(formatTime(engine.states[selectedDeck]?.durationMs ?: 0L), color = Color.LightGray, fontSize = 7.sp)
                            IconButton(onClick = { engine.togglePlayback(selectedDeck) },
                                enabled = engine.states[selectedDeck]?.isVideo == true && engine.states[selectedDeck]?.isReady == true, modifier = Modifier.size(25.dp)) {
                                Icon(if (engine.states[selectedDeck]?.isPlaying == true) Icons.Default.Pause else Icons.Default.PlayArrow, null, tint = Blue, modifier = Modifier.size(17.dp))
                            }
                        }
                        Text("MONITOR • DECK $selectedDeck • ${engine.states[selectedDeck]?.title ?: "No video loaded"}", color = Color.LightGray, fontSize = 7.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Column(Modifier.weight(1.15f).fillMaxHeight().clip(RoundedCornerShape(7.dp)).border(1.dp, Blue.copy(.55f), RoundedCornerShape(7.dp)).background(Panel).padding(5.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Playlist", color = White, fontSize = 11.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
                            TextButton(onClick = {
                                if (engine.states[selectedDeck]?.spectrum?.isNotEmpty() == true) {
                                    engine.stopVisualizer(selectedDeck)
                                    status = "Live spectrum stopped"
                                } else spectrumPermission.launch(android.Manifest.permission.RECORD_AUDIO)
                            }, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)) {
                                Text("▥ SPECTRUM", color = Blue, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                            }
                            TextButton(onClick = {
                                val uri = deckUris[selectedDeck]
                                if (uri == null) status = "Load a track into Deck $selectedDeck before pre-listening"
                                else {
                                    runCatching {
                                        previewPlayer.stop()
                                        previewPlayer.clearMediaItems()
                                        previewPlayer.setMediaItem(MediaItem.fromUri(uri))
                                        previewPlayer.prepare()
                                        previewPlayer.play()
                                        previewPlaying = true
                                        status = "Pre-listening Deck $selectedDeck on device output"
                                    }.onFailure { status = "Pre-listen unavailable: " + it.message }
                                }
                            }, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)) {
                                Text("♫ PRE-LISTEN", color = Gold, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                            }
                            if (previewPlaying) TextButton(onClick = { previewPlayer.pause(); previewPlaying = false; status = "Pre-listen paused" }, contentPadding = PaddingValues(horizontal = 2.dp, vertical = 0.dp)) {
                                Text("Ⅱ", color = White, fontSize = 11.sp)
                            }
                        }
                        listOf("A", "B", "C", "D").forEach { d ->
                            val s = engine.states[d] ?: DeckPlaybackState()
                            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(d, color = deckColor(d), fontWeight = FontWeight.Black, fontSize = 9.sp)
                                Spacer(Modifier.width(4.dp))
                                Text(s.title, color = White, fontSize = 8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                Text(formatTime(s.durationMs), color = Color.LightGray, fontSize = 8.sp)
                            }
                        }
                    }
                    Column(Modifier.weight(.82f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        ActionButton("♫  LOAD TO SELECTED DECK", Blue) { audioPicker.launch(arrayOf("audio/*")) }
                        ActionButton("▣  VIDEO TO SELECTED DECK", Red) { videoPicker.launch(arrayOf("video/*")) }
                        ActionButton("●  RECORD MIX", Green) { status = "Mix recording is not implemented yet." }
                        ActionButton("↗  SHARE MIX", Color(0xFFFF8A00)) { status = "Share becomes available after recording/export is implemented." }
                        ActionButton("⇩  EXPORT MIX", Color(0xFF0759D5)) { status = "Export is not implemented yet." }
                    }
                }
                Row(Modifier.fillMaxWidth().weight(.30f).background(Color.Black), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("⚡ PROFESSIONAL DJ MIXING EXPERIENCE", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Black)
                    Text("⚡ Fast & Smooth     ◆ Secure & Reliable     ★ Offline Ready  •  $status", color = White, fontSize = 7.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("DJAY DAN FULANI  ♛", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}

@Composable
private fun DeckPanel(
    name: String, accent: Color, state: DeckPlaybackState, modifier: Modifier,
    onLoad: () -> Unit, onLoadVideo: () -> Unit, onPlay: () -> Unit, onStop: () -> Unit, onSeek: (Float, Long) -> Unit,
    onPitch: (Float) -> Unit, onSetCue: () -> Unit, onReturnCue: () -> Unit,
    onLoop: () -> Unit, onHotCue: (Int) -> Unit, onJog: (Long) -> Unit, onReverb: () -> Unit,
    onSync: () -> Unit, onMaster: () -> Unit
) {
    val duration = state.durationMs.coerceAtLeast(0L)
    val pos = state.positionMs.coerceIn(0L, duration)
    val artwork = remember(state.artworkBytes) {
        state.artworkBytes?.let { bytes -> runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull() }
    }
    Row(modifier.clip(RoundedCornerShape(8.dp)).background(Panel)
        .border(1.dp, accent.copy(alpha = .85f), RoundedCornerShape(8.dp)).padding(5.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(Modifier.width(70.dp).fillMaxHeight().clip(RoundedCornerShape(5.dp)).background(Color(0xFF111B2B)), contentAlignment = Alignment.Center) {
            if (artwork != null) {
                Image(bitmap = artwork.asImageBitmap(), contentDescription = "Album artwork for ${state.title}",
                    modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Icon(Icons.Default.Album, null, tint = accent, modifier = Modifier.size(27.dp))
            }
        }
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(23.dp).clip(CircleShape).background(accent), contentAlignment = Alignment.Center) {
                    Text(name, color = Color.Black, fontWeight = FontWeight.Black, fontSize = 12.sp)
                }
                Text("  DECK $name", color = White, fontSize = 10.sp, fontWeight = FontWeight.Black)
                Spacer(Modifier.weight(1f))
                Text(if (state.bpm > 0f) "BPM: ${String.format(Locale.US, "%.1f", state.bpm)}" else "BPM: SCAN", color = accent, fontSize = 9.sp, fontWeight = FontWeight.Black)
                TinyControl(if (state.isMaster) "MASTER ✓" else "MASTER", true, Gold, onMaster)
                TinyControl("SYNC", state.isReady && !state.isMaster, accent, onSync)
            }
            Text(state.title, color = White, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(state.artist, color = accent, fontSize = 8.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Canvas(Modifier.fillMaxWidth().height(20.dp)) {
                val mid = size.height / 2
                val bars = 64
                for (i in 0 until bars) {
                    val wave = state.waveform.getOrNull(i) ?: 0.025f
                    val h = 1.dp.toPx() + wave * size.height * .90f
                    drawLine(accent.copy(alpha = if (state.waveform.isEmpty()) .35f else .95f), androidx.compose.ui.geometry.Offset(i * size.width / bars, mid-h/2),
                        androidx.compose.ui.geometry.Offset(i * size.width / bars, mid+h/2), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                }
            }
            Slider(value = if (duration > 0) pos.toFloat()/duration else 0f, onValueChange = { if (duration > 0) onSeek(it, duration) },
                enabled = duration > 0, modifier = Modifier.height(17.dp),
                colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent, inactiveTrackColor = Color.DarkGray))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("PITCH", color = Color.LightGray, fontSize = 7.sp, fontWeight = FontWeight.Bold)
                Slider(value = state.pitchPercent, onValueChange = onPitch, valueRange = -16f..16f,
                    modifier = Modifier.weight(1f).height(17.dp),
                    colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent, inactiveTrackColor = Color.DarkGray))
                Text(String.format(Locale.US, "%+.1f%%", state.pitchPercent), color = accent, fontSize = 7.sp, fontWeight = FontWeight.Bold)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(formatTime(pos), color = Color.LightGray, fontSize = 6.sp)
                Spacer(Modifier.weight(1f))
                TinyControl("CUE", state.isReady, accent, onSetCue)
                TinyControl("GO", state.isReady, accent, onReturnCue)
                TinyControl(if (state.loopEnabled) "L✓" else "LOOP", state.isReady, accent, onLoop)
                (1..4).forEach { slot -> TinyControl("$slot", state.isReady, accent) { onHotCue(slot) } }
                TinyControl(if (state.reverbEnabled) "FX✓" else "FX", state.isReady, accent, onReverb)
                TinyControl("AUDIO", true, accent, onLoad)
                TinyControl("VIDEO", true, Red, onLoadVideo)
                IconButton(onClick = onPlay, enabled = state.isReady, modifier = Modifier.size(22.dp)) {
                    Icon(if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, null, tint = accent, modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = onStop, enabled = state.isReady, modifier = Modifier.size(22.dp)) {
                    Icon(Icons.Default.Stop, null, tint = White, modifier = Modifier.size(15.dp))
                }
                Text(formatTime(duration), color = Color.LightGray, fontSize = 6.sp)
            }
        }
        Column(Modifier.width(76.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Box(Modifier.size(68.dp).clip(CircleShape).background(Color(0xFF02050B)).border(3.dp, accent, CircleShape)
                .clickable(enabled = state.isReady) { onPlay() }
                .pointerInput(state.isReady, pos) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        if (state.isReady) onJog((dragAmount.x * 28f).toLong())
                    }
                }, contentAlignment = Alignment.Center) {
                Box(Modifier.size(20.dp).clip(CircleShape).background(accent))
            }
            Text("JOG", color = Color.LightGray, fontSize = 7.sp)
        }
    }
}

@Composable
private fun TinyControl(label: String, enabled: Boolean, accent: Color, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, enabled = enabled, contentPadding = PaddingValues(horizontal = 5.dp, vertical = 0.dp),
        modifier = Modifier.height(21.dp), border = androidx.compose.foundation.BorderStroke(1.dp, accent.copy(.6f))) {
        Text(label, fontSize = 7.sp, color = if (enabled) accent else Color.Gray)
    }
}

@Composable
private fun MixerPanel(
    modifier: Modifier, master: Float, onMaster: (Float) -> Unit,
    cross: Float, onCross: (Float) -> Unit, onGain: (String, Float) -> Unit,
    onEq: (String, String, Float) -> Unit, onFilter: (String, Float) -> Unit
) {
    Column(modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xFF0B1120))
        .border(1.dp, Color(0xFF354967), RoundedCornerShape(8.dp)).padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceEvenly) {
        Text("▥", color = Blue, fontSize = 16.sp, fontWeight = FontWeight.Black)
        Text("MIXER", color = White, fontSize = 8.sp, fontWeight = FontWeight.Black)
        listOf("A", "B", "C", "D").forEach { deck ->
            var gain by remember(deck) { mutableFloatStateOf(1f) }
            Text(deck, color = deckColor(deck), fontSize = 8.sp, fontWeight = FontWeight.Black)
            Slider(value = gain, onValueChange = { gain = it; onGain(deck, it) }, modifier = Modifier.width(45.dp).height(18.dp),
                colors = SliderDefaults.colors(thumbColor = deckColor(deck), activeTrackColor = deckColor(deck)))
            listOf("LOW", "MID", "HIGH").forEach { band ->
                var eq by remember(deck, band) { mutableFloatStateOf(0f) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(band.take(1), color = Color.LightGray, fontSize = 6.sp)
                    Slider(value = eq, onValueChange = { eq = it; onEq(deck, band, it) },
                        valueRange = -1f..1f, modifier = Modifier.width(42.dp).height(15.dp),
                        colors = SliderDefaults.colors(thumbColor = deckColor(deck), activeTrackColor = deckColor(deck)))
                }
            }
            var filter by remember(deck) { mutableFloatStateOf(0f) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("F", color = Color.LightGray, fontSize = 6.sp)
                Slider(value = filter, onValueChange = { filter = it; onFilter(deck, it) },
                    valueRange = -1f..1f, modifier = Modifier.width(42.dp).height(15.dp),
                    colors = SliderDefaults.colors(thumbColor = Gold, activeTrackColor = Gold))
            }
        }
        Text("MASTER", color = Gold, fontSize = 7.sp, fontWeight = FontWeight.Bold)
        Slider(value = master, onValueChange = onMaster, modifier = Modifier.width(55.dp).height(19.dp),
            colors = SliderDefaults.colors(thumbColor = Gold, activeTrackColor = Gold))
        Text("CROSSFADER", color = White, fontSize = 7.sp, fontWeight = FontWeight.Bold)
        Slider(value = cross, onValueChange = onCross, valueRange = -1f..1f, modifier = Modifier.width(70.dp).height(20.dp),
            colors = SliderDefaults.colors(thumbColor = Gold, activeTrackColor = Gold))
    }
}

@Composable
private fun ColumnScope.ActionButton(label: String, color: Color, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth().weight(1f),
        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 0.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Color.White),
        shape = RoundedCornerShape(6.dp)) {
        Text(label, fontSize = 8.sp, fontWeight = FontWeight.Black, maxLines = 1)
    }
}

private fun deckColor(deck: String): Color = when(deck) { "A" -> Blue; "B" -> Red; "C" -> Purple; else -> Green }
private fun formatTime(ms: Long): String {
    val sec = (ms / 1000L).coerceAtLeast(0L)
    return String.format(Locale.US, "%02d:%02d", sec / 60L, sec % 60L)
}

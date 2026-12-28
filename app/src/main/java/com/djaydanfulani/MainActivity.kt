package com.djaydanfulani

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.Locale

private val Navy = Color(0xFF070D1B)
private val Panel = Color(0xFF101A2B)
private val Gold = Color(0xFFFFC928)
private val Blue = Color(0xFF168BFF)
private val Red = Color(0xFFFF304B)
private val Purple = Color(0xFFB83CFF)
private val Green = Color(0xFF19D85B)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { DJayApp() }
    }

    private fun displayName(uri: Uri): String {
        var name = uri.lastPathSegment ?: "Selected audio"
        contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0 && cursor.moveToFirst()) name = cursor.getString(index) ?: name
        }
        return name
    }

    @Composable
    private fun DJayApp() {
        val engine = remember { FourDeckAudioEngine(applicationContext) }
        var selectedDeck by remember { mutableStateOf("A") }
        var selectedTab by remember { mutableStateOf("HOME") }
        var status by remember { mutableStateOf("Choose an audio file for any deck to begin playback.") }

        DisposableEffect(engine) {
            onDispose { engine.release() }
        }

        val picker = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument()
        ) { uri: Uri? ->
            if (uri != null) {
                runCatching {
                    contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val name = displayName(uri)
                engine.load(selectedDeck, uri, name)
                status = "Loaded $name into Deck $selectedDeck. Press PLAY to hear it."
            } else {
                status = "Media selection cancelled."
            }
        }

        LaunchedEffect(engine) {
            while (true) {
                engine.refreshPositions()
                delay(250)
            }
        }

        MaterialTheme(colorScheme = darkColorScheme(
            primary = Gold, background = Navy, surface = Panel,
            onPrimary = Color.Black, onBackground = Color.White, onSurface = Color.White
        )) {
            Surface(Modifier.fillMaxSize(), color = Navy) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Column(
                            Modifier.fillMaxWidth()
                                .border(1.dp, Gold.copy(alpha = .75f), RoundedCornerShape(16.dp))
                                .background(Panel, RoundedCornerShape(16.dp)).padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("♛  DJAY DAN FULANI  ♛", color = Gold, fontSize = 25.sp, fontWeight = FontWeight.Black)
                            Text("MIX  •  PLAY  •  ENJOY", color = Color.LightGray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text("PROFESSIONAL ANDROID DJ MIXING STUDIO", color = Blue, fontSize = 10.sp)
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf("HOME", "LIBRARY", "VIDEO", "EFFECTS", "SAMPLER", "RECORDER", "SETTINGS").forEach { tab ->
                                NavigationChip(tab, selectedTab == tab, Modifier.weight(1f)) { selectedTab = tab }
                            }
                        }
                    }
                    item {
                        Text("FOUR-DECK WORKSTATION", color = Gold, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text("Each deck has its own player. Load up to four tracks and play them independently.", color = Color.LightGray, fontSize = 12.sp)
                    }
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                DeckCard("A", Blue, engine.states["A"] ?: DeckPlaybackState(), Modifier.weight(1f),
                                    onLoad = { selectedDeck = "A"; picker.launch(arrayOf("audio/*")) },
                                    onPlay = { engine.togglePlayback("A") }, onStop = { engine.stop("A") },
                                    onSeek = { fraction, length -> engine.seek("A", (fraction * length).toLong()) })
                                DeckCard("B", Red, engine.states["B"] ?: DeckPlaybackState(), Modifier.weight(1f),
                                    onLoad = { selectedDeck = "B"; picker.launch(arrayOf("audio/*")) },
                                    onPlay = { engine.togglePlayback("B") }, onStop = { engine.stop("B") },
                                    onSeek = { fraction, length -> engine.seek("B", (fraction * length).toLong()) })
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                DeckCard("C", Purple, engine.states["C"] ?: DeckPlaybackState(), Modifier.weight(1f),
                                    onLoad = { selectedDeck = "C"; picker.launch(arrayOf("audio/*")) },
                                    onPlay = { engine.togglePlayback("C") }, onStop = { engine.stop("C") },
                                    onSeek = { fraction, length -> engine.seek("C", (fraction * length).toLong()) })
                                DeckCard("D", Green, engine.states["D"] ?: DeckPlaybackState(), Modifier.weight(1f),
                                    onLoad = { selectedDeck = "D"; picker.launch(arrayOf("audio/*")) },
                                    onPlay = { engine.togglePlayback("D") }, onStop = { engine.stop("D") },
                                    onSeek = { fraction, length -> engine.seek("D", (fraction * length).toLong()) })
                            }
                        }
                    }
                    item {
                        InfoPanel("CENTRAL MIXER — NEXT STAGE", Gold,
                            "Independent playback is now connected. PCM master mixing, channel EQ, filters, meters and crossfader are not implemented yet.")
                    }
                    item {
                        InfoPanel("VIDEO / MASTER MONITOR — NEXT STAGE", Blue,
                            "Live video playback and routing video audio into the deck engine will be added after the audio foundation.")
                    }
                    item {
                        Text("PLAYBACK STATUS", color = Gold, fontWeight = FontWeight.Bold)
                        Text(status, color = Color.LightGray, fontSize = 12.sp)
                        Text("Four independent Media3 players. Oboe low-latency PCM mixing and BPM sync remain future work.",
                            color = Red, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun NavigationChip(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    TextButton(
        onClick = onClick, modifier = modifier,
        contentPadding = PaddingValues(horizontal = 1.dp, vertical = 3.dp),
        colors = ButtonDefaults.textButtonColors(contentColor = if (selected) Gold else Color.White)
    ) { Text(label, fontSize = 8.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
}

@Composable
private fun DeckCard(
    label: String, accent: Color, state: DeckPlaybackState, modifier: Modifier,
    onLoad: () -> Unit, onPlay: () -> Unit, onStop: () -> Unit,
    onSeek: (Float, Long) -> Unit
) {
    val duration = state.durationMs.coerceAtLeast(0L)
    val position = state.positionMs.coerceIn(0L, duration.coerceAtLeast(0L))
    Column(
        modifier = modifier.border(1.dp, accent.copy(alpha = .8f), RoundedCornerShape(12.dp))
            .background(Panel, RoundedCornerShape(12.dp)).padding(9.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("DECK $label", color = accent, fontWeight = FontWeight.Black, fontSize = 16.sp)
            Spacer(Modifier.weight(1f))
            Text(if (state.isReady) "READY" else "— BPM", color = accent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.MusicNote, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(5.dp))
            Text(state.title, color = Color.White, fontSize = 10.sp, maxLines = 2)
        }
        Slider(
            value = if (duration > 0L) position.toFloat() / duration.toFloat() else 0f,
            onValueChange = { if (duration > 0L) onSeek(it, duration) },
            enabled = duration > 0L,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
            modifier = Modifier.height(22.dp)
        )
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text(formatTime(position), color = Color.LightGray, fontSize = 9.sp)
            Text(formatTime(duration), color = Color.LightGray, fontSize = 9.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(
                onClick = onLoad, modifier = Modifier.weight(1.2f),
                contentPadding = PaddingValues(horizontal = 3.dp, vertical = 2.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black)
            ) {
                Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(13.dp))
                Text("LOAD", fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = onPlay, enabled = state.isReady, modifier = Modifier.size(34.dp)) {
                Icon(if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (state.isPlaying) "Pause Deck $label" else "Play Deck $label",
                    tint = accent)
            }
            IconButton(onClick = onStop, enabled = state.isReady, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Default.Stop, contentDescription = "Stop Deck $label", tint = Color.White)
            }
        }
        state.error?.let { Text(it, color = Red, fontSize = 9.sp) }
    }
}

@Composable
private fun InfoPanel(title: String, accent: Color, detail: String) {
    Column(
        Modifier.fillMaxWidth().border(1.dp, accent.copy(alpha = .6f), RoundedCornerShape(12.dp))
            .background(Panel, RoundedCornerShape(12.dp)).padding(14.dp)
    ) {
        Text(title, color = accent, fontWeight = FontWeight.Bold)
        Text(detail, color = Color.LightGray, fontSize = 12.sp)
    }
}

private fun formatTime(milliseconds: Long): String {
    val seconds = (milliseconds / 1000L).coerceAtLeast(0L)
    return String.format(Locale.US, "%02d:%02d", seconds / 60L, seconds % 60L)
}

package com.djaydanfulani

import android.net.Uri
import android.os.Bundle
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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
}

private data class DeckInfo(val label: String, val color: Color)

@Composable
private fun DJayApp() {
    var selectedTab by remember { mutableStateOf("HOME") }
    var selectedDeck by remember { mutableStateOf("A") }
    var loadedNames by remember { mutableStateOf(mapOf<String, String>()) }
    var status by remember { mutableStateOf("Audio engine integration is the next development stage.") }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            loadedNames = loadedNames + (selectedDeck to (uri.lastPathSegment ?: "Selected audio"))
            status = "Media selected for Deck $selectedDeck. Decoder and playback integration are pending."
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
                    Text("Choose a deck, then select an audio file from your device.", color = Color.LightGray, fontSize = 12.sp)
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DeckCard(DeckInfo("A", Blue), loadedNames["A"], Modifier.weight(1f), selectedDeck == "A") {
                                selectedDeck = "A"; picker.launch(arrayOf("audio/*"))
                            }
                            DeckCard(DeckInfo("B", Red), loadedNames["B"], Modifier.weight(1f), selectedDeck == "B") {
                                selectedDeck = "B"; picker.launch(arrayOf("audio/*"))
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DeckCard(DeckInfo("C", Purple), loadedNames["C"], Modifier.weight(1f), selectedDeck == "C") {
                                selectedDeck = "C"; picker.launch(arrayOf("audio/*"))
                            }
                            DeckCard(DeckInfo("D", Green), loadedNames["D"], Modifier.weight(1f), selectedDeck == "D") {
                                selectedDeck = "D"; picker.launch(arrayOf("audio/*"))
                            }
                        }
                    }
                }
                item {
                    InfoPanel("CENTRAL MIXER", Gold,
                        "Four-channel DSP mixer, EQ, filters, meters and crossfader are scheduled for the audio-engine stage.")
                }
                item {
                    InfoPanel("VIDEO / MASTER MONITOR", Blue,
                        "Live video playback and synchronized master output will be connected in a later stage.")
                }
                item {
                    Text("PROJECT STATUS", color = Gold, fontWeight = FontWeight.Bold)
                    Text(status, color = Color.LightGray, fontSize = 12.sp)
                    Text("Foundation UI only — no audio playback or BPM detection is claimed yet.",
                        color = Red, fontSize = 11.sp, fontWeight = FontWeight.Bold)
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
private fun DeckCard(info: DeckInfo, trackName: String?, modifier: Modifier, selected: Boolean, onLoad: () -> Unit) {
    Column(
        modifier = modifier.border(if (selected) 2.dp else 1.dp,
            info.color.copy(alpha = if (selected) 1f else .65f), RoundedCornerShape(12.dp))
            .background(Panel, RoundedCornerShape(12.dp)).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("DECK ${info.label}", color = info.color, fontWeight = FontWeight.Black, fontSize = 16.sp)
            Spacer(Modifier.weight(1f))
            Text("BPM —", color = info.color, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.MusicNote, contentDescription = null, tint = info.color, modifier = Modifier.size(25.dp))
            Spacer(Modifier.width(6.dp))
            Text(trackName ?: "No track loaded", color = Color.White, fontSize = 11.sp, maxLines = 2)
        }
        Text("Waveform appears after media analysis", color = Color.Gray, fontSize = 9.sp)
        Button(
            onClick = onLoad, modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = info.color, contentColor = Color.Black),
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
        ) {
            Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text("LOAD AUDIO", fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
        Text("Playback • Cue • Sync • Jog: pending audio engine", color = Color.LightGray, fontSize = 9.sp)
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

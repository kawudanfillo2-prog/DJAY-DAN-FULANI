package com.djaydanfulani

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.PlaybackParameters
import androidx.media3.exoplayer.ExoPlayer
import androidx.compose.runtime.mutableStateMapOf
import java.util.concurrent.Executors
import android.media.audiofx.Equalizer
import android.media.audiofx.PresetReverb

/**
 * First real playback layer: four independent Media3 players.
 * This is not yet the planned low-latency PCM/Oboe mixer.
 */
data class DeckPlaybackState(
    val title: String = "No track loaded",
    val artist: String = "DJAY DAN FULANI",
    val artworkBytes: ByteArray? = null,
    val isReady: Boolean = false,
    val isPlaying: Boolean = false,
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val error: String? = null,
    val pitchPercent: Float = 0f,
    val loopEnabled: Boolean = false,
    val reverbEnabled: Boolean = false,
    val bpm: Float = 0f,
    val waveform: List<Float> = emptyList(),
    val isMaster: Boolean = false,
    val isVideo: Boolean = false,
    val syncActive: Boolean = false
)

class FourDeckAudioEngine(context: Context) {
    private val appContext = context.applicationContext
    private val players: Map<String, ExoPlayer> = listOf("A", "B", "C", "D").associateWith {
        ExoPlayer.Builder(appContext).build()
    }
    val states = mutableStateMapOf<String, DeckPlaybackState>().apply {
        listOf("A", "B", "C", "D").forEach { put(it, DeckPlaybackState(isMaster = it == "A")) }
    }
    private val channelGains = mutableMapOf("A" to 1f, "B" to 1f, "C" to 1f, "D" to 1f)
    private var masterGain = 1f
    private var crossfader = 0f
    private val equalizers = mutableMapOf<String, Equalizer>()
    private val reverbs = mutableMapOf<String, PresetReverb>()
    private val eqValues = mutableMapOf<String, MutableMap<String, Float>>()
    private val filterValues = mutableMapOf<String, Float>()
    private val cuePoints = mutableMapOf<String, Long>()
    private val hotCues = mutableMapOf<String, MutableMap<Int, Long>>()
    private val loopRanges = mutableMapOf<String, Pair<Long, Long>>()
    private val analysisExecutor = Executors.newFixedThreadPool(2)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val loadTokens = mutableMapOf<String, Int>()
    private var masterDeck = "A"

    private fun crossfadeGain(deck: String): Float = when (deck) {
        "A", "C" -> if (crossfader > 0f) 1f - crossfader else 1f
        "B", "D" -> if (crossfader < 0f) 1f + crossfader else 1f
        else -> 1f
    }

    private fun applyVolume(deck: String) {
        val gain = (channelGains[deck] ?: 1f) * masterGain * crossfadeGain(deck)
        players[deck]?.volume = gain.coerceIn(0f, 1f)
    }

    fun setChannelGain(deck: String, gain: Float) {
        channelGains[deck] = gain.coerceIn(0f, 1f)
        applyVolume(deck)
    }

    fun setMasterGain(gain: Float) {
        masterGain = gain.coerceIn(0f, 1f)
        players.keys.forEach(::applyVolume)
    }

    fun setCrossfader(value: Float) {
        crossfader = value.coerceIn(-1f, 1f)
        players.keys.forEach(::applyVolume)
    }

    init {
        players.forEach { (deck, player) ->
            player.addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    update(deck) { it.copy(isPlaying = isPlaying) }
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_READY && equalizers[deck] == null) {
                        runCatching {
                            Equalizer(0, player.audioSessionId).also { eq ->
                                eq.enabled = true
                                equalizers[deck] = eq
                                listOf("LOW", "MID", "HIGH").forEach { band ->
                                    eqValues.getOrPut(deck) { mutableMapOf() }[band] = 0f
                                }
                            }
                        }
                    }
                    update(deck) {
                        it.copy(
                            isReady = playbackState == Player.STATE_READY,
                            durationMs = player.duration.coerceAtLeast(0L),
                            positionMs = player.currentPosition.coerceAtLeast(0L)
                        )
                    }
                }

                override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                    update(deck) { it.copy(error = error.message ?: "Playback error", isPlaying = false) }
                }
            })
        }
    }

    fun load(deck: String, uri: Uri, displayName: String, isVideo: Boolean = false) {
        val player = players[deck] ?: return
        val token = (loadTokens[deck] ?: 0) + 1
        loadTokens[deck] = token
        cuePoints.remove(deck)
        hotCues.remove(deck)
        loopRanges.remove(deck)
        val retriever = MediaMetadataRetriever()
        val metadata = runCatching {
            retriever.setDataSource(appContext, uri)
            Triple(
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE),
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST),
                retriever.embeddedPicture
            )
        }.getOrNull()
        runCatching { retriever.release() }
        update(deck) {
            DeckPlaybackState(
                title = metadata?.first?.takeIf { it.isNotBlank() } ?: displayName,
                artist = metadata?.second?.takeIf { it.isNotBlank() } ?: "DJAY DAN FULANI",
                artworkBytes = metadata?.third
            )
        }
        player.stop()
        player.clearMediaItems()
        player.setMediaItem(MediaItem.fromUri(uri))
        player.prepare()
        analysisExecutor.execute {
            val detected = BpmAnalyzer.analyze(appContext, uri)
            mainHandler.post {
                if (loadTokens[deck] == token) {
                    if (detected != null) {
                        update(deck) { it.copy(bpm = detected.bpm, waveform = detected.waveform) }
                    } else {
                        update(deck) { it.copy(error = "BPM could not be detected for this file") }
                    }
                }
            }
        }
    }

    fun setMasterDeck(deck: String) {
        if (deck !in players.keys) return
        masterDeck = deck
        states.keys.toList().forEach { key -> update(key) { it.copy(isMaster = key == deck, syncActive = false) } }
    }

    fun syncToMaster(deck: String) {
        if (deck == masterDeck) return
        val targetBpm = states[masterDeck]?.bpm ?: 0f
        val sourceBpm = states[deck]?.bpm ?: 0f
        val player = players[deck] ?: return
        if (targetBpm <= 0f || sourceBpm <= 0f || player.mediaItemCount == 0) {
            update(deck) { it.copy(error = "Load tracks and wait for BPM analysis before SYNC") }
            return
        }
        val speed = (targetBpm / sourceBpm).coerceIn(0.5f, 2f)
        player.playbackParameters = PlaybackParameters(speed, 1f)
        val beatMs = (60000f / targetBpm).toLong().coerceAtLeast(1L)
        val current = player.currentPosition.coerceAtLeast(0L)
        val aligned = ((current + beatMs / 2) / beatMs) * beatMs
        player.seekTo(aligned.coerceAtMost(player.duration.coerceAtLeast(aligned)))
        update(deck) { it.copy(pitchPercent = (speed - 1f) * 100f, syncActive = true) }
    }

    fun player(deck: String): ExoPlayer? = players[deck]

    fun togglePlayback(deck: String) {
        val player = players[deck] ?: return
        if (player.isPlaying) player.pause()
        else if (player.mediaItemCount > 0) player.play()
    }

    fun stop(deck: String) {
        players[deck]?.let { player ->
            player.pause()
            player.seekTo(0L)
            update(deck) { it.copy(isPlaying = false, positionMs = 0L) }
        }
    }

    fun nudge(deck: String, deltaMs: Long) {
        val player = players[deck] ?: return
        if (player.mediaItemCount == 0) return
        val target = (player.currentPosition + deltaMs).coerceIn(0L, player.duration.coerceAtLeast(0L))
        player.seekTo(target)
        update(deck) { it.copy(positionMs = target) }
    }

    fun seek(deck: String, positionMs: Long) {
        players[deck]?.seekTo(positionMs.coerceAtLeast(0L))
        update(deck) { it.copy(positionMs = positionMs.coerceAtLeast(0L)) }
    }


    fun setCue(deck: String) {
        val player = players[deck] ?: return
        if (player.mediaItemCount == 0) return
        cuePoints[deck] = player.currentPosition.coerceAtLeast(0L)
    }

    fun returnToCue(deck: String) {
        val player = players[deck] ?: return
        if (player.mediaItemCount == 0) return
        player.seekTo(cuePoints[deck] ?: 0L)
        player.pause()
    }

    fun setOrTriggerHotCue(deck: String, slot: Int) {
        val player = players[deck] ?: return
        if (slot !in 1..4 || player.mediaItemCount == 0) return
        val cues = hotCues.getOrPut(deck) { mutableMapOf() }
        val saved = cues[slot]
        if (saved == null) cues[slot] = player.currentPosition.coerceAtLeast(0L)
        else player.seekTo(saved)
    }

    fun toggleLoop(deck: String) {
        val player = players[deck] ?: return
        if (player.mediaItemCount == 0) return
        val enabled = !(states[deck]?.loopEnabled ?: false)
        if (enabled) {
            val start = player.currentPosition.coerceAtLeast(0L)
            val end = (start + 4000L).coerceAtMost(player.duration.coerceAtLeast(start + 4000L))
            loopRanges[deck] = start to end
        } else {
            loopRanges.remove(deck)
        }
        update(deck) { it.copy(loopEnabled = enabled) }
    }

    fun toggleReverb(deck: String) {
        val player = players[deck] ?: return
        if (player.mediaItemCount == 0) return
        val enabled = !(states[deck]?.reverbEnabled ?: false)
        runCatching {
            val effect = reverbs[deck] ?: PresetReverb(0, player.audioSessionId).also { reverbs[deck] = it }
            effect.preset = PresetReverb.PRESET_LARGEHALL
            effect.enabled = enabled
        }.onFailure {
            update(deck) { it.copy(error = "Reverb unavailable on this device") }
            return
        }
        update(deck) { it.copy(reverbEnabled = enabled) }
    }

    fun setEq(deck: String, band: String, normalized: Float) {
        val eq = equalizers[deck] ?: return
        val targetHz = when (band) { "LOW" -> 100; "MID" -> 1000; else -> 10000 }
        runCatching {
            val count = eq.numberOfBands.toInt()
            if (count <= 0) return
            val index = (0 until count).minByOrNull { kotlin.math.abs(eq.getCenterFreq(it.toShort()) / 1000 - targetHz) } ?: return
            val range = eq.bandLevelRange
            val bounded = normalized.coerceIn(-1f, 1f)
            val level = (range[0] + (bounded + 1f) / 2f * (range[1] - range[0])).toInt().toShort()
            eq.setBandLevel(index.toShort(), level)
            eqValues.getOrPut(deck) { mutableMapOf() }[band] = bounded
        }
    }

    fun setFilter(deck: String, normalized: Float) {
        val eq = equalizers[deck] ?: return
        val value = normalized.coerceIn(-1f, 1f)
        filterValues[deck] = value
        runCatching {
            val range = eq.bandLevelRange
            val bands = eq.numberOfBands.toInt()
            for (i in 0 until bands) {
                val hz = eq.getCenterFreq(i.toShort()) / 1000
                val cut = when {
                    value > 0f && hz < 1200 -> value * 0.85f
                    value < 0f && hz > 1200 -> -value * 0.85f
                    else -> 0f
                }
                val base = when {
                    hz < 250 -> eqValues[deck]?.get("LOW") ?: 0f
                    hz < 4000 -> eqValues[deck]?.get("MID") ?: 0f
                    else -> eqValues[deck]?.get("HIGH") ?: 0f
                }
                val normalizedLevel = (base * 0.5f - cut).coerceIn(-1f, 1f)
                val level = (range[0] + (normalizedLevel + 1f) / 2f * (range[1] - range[0])).toInt().toShort()
                eq.setBandLevel(i.toShort(), level)
            }
        }
    }

    fun setPitch(deck: String, percent: Float) {
        val bounded = percent.coerceIn(-16f, 16f)
        players[deck]?.playbackParameters = PlaybackParameters(1f + bounded / 100f, 1f)
        update(deck) { it.copy(pitchPercent = bounded) }
    }

    fun setVolume(deck: String, volume: Float) {
        setChannelGain(deck, volume)
    }

    fun refreshPositions() {
        players.forEach { (deck, player) ->
            if (player.mediaItemCount > 0) {
                val loop = loopRanges[deck]
                if (loop != null && player.isPlaying && player.currentPosition >= loop.second) {
                    player.seekTo(loop.first)
                }
                update(deck) {
                    it.copy(
                        durationMs = player.duration.coerceAtLeast(0L),
                        positionMs = player.currentPosition.coerceAtLeast(0L),
                        isPlaying = player.isPlaying
                    )
                }
            }
        }
    }

    fun release() {
        equalizers.values.forEach { runCatching { it.enabled = false; it.release() } }
        equalizers.clear()
        reverbs.values.forEach { runCatching { it.enabled = false; it.release() } }
        reverbs.clear()
        analysisExecutor.shutdownNow()
        players.values.forEach { it.release() }
    }

    private inline fun update(deck: String, transform: (DeckPlaybackState) -> DeckPlaybackState) {
        states[deck] = transform(states[deck] ?: DeckPlaybackState())
    }
}

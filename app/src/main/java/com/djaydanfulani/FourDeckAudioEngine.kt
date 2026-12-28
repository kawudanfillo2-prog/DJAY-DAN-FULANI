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
import android.media.audiofx.Visualizer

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
    val syncActive: Boolean = false,
    val spectrum: List<Float> = emptyList()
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
    private val visualizers = mutableMapOf<String, Visualizer>()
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
                artworkBytes = metadata?.third,
                isVideo = isVideo
            )
        }
        player.stop()
        player.clearMediaItems()
        player.setMediaItem(MediaItem.fromUri(uri))
        player.prepare()
        applyVolume(deck)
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
        // Estimate phase against the master's current beat position rather than
        // assuming every track's first sample is beat zero.
        val masterPlayer = players[masterDeck]
        val masterPosition = masterPlayer?.currentPosition?.coerceAtLeast(0L) ?: 0L
        val masterSpeed = masterPlayer?.playbackParameters?.speed ?: 1f
        val beatMs = (60000f / targetBpm).toLong().coerceAtLeast(1L)
        val masterBeatPosition = (masterPosition * masterSpeed).toLong()
        val targetPhase = masterBeatPosition % beatMs
        val current = player.currentPosition.coerceAtLeast(0L)
        val currentPhase = (current * speed).toLong() % beatMs
        val phaseDelta = targetPhase - currentPhase
        val correction = when {
            phaseDelta > beatMs / 2 -> phaseDelta - beatMs
            phaseDelta < -beatMs / 2 -> phaseDelta + beatMs
            else -> phaseDelta
        }
        val aligned = (current + (correction / speed).toLong()).coerceAtLeast(0L)
        player.seekTo(aligned.coerceAtMost(player.duration.coerceAtLeast(aligned)))
        update(deck) { it.copy(pitchPercent = (speed - 1f) * 100f, syncActive = true) }
    }

    fun player(deck: String): ExoPlayer? = players[deck]

    fun startVisualizer(deck: String): Boolean {
        val player = players[deck] ?: return false
        if (player.audioSessionId <= 0 || player.mediaItemCount == 0) return false
        return runCatching {
            visualizers.remove(deck)?.release()
            val visualizer = Visualizer(player.audioSessionId)
            visualizer.captureSize = Visualizer.getCaptureSizeRange()[1]
            visualizer.setDataCaptureListener(object : Visualizer.OnDataCaptureListener {
                override fun onWaveFormDataCapture(v: Visualizer, waveform: ByteArray, samplingRate: Int) = Unit
                override fun onFftDataCapture(v: Visualizer, fft: ByteArray, samplingRate: Int) {
                    val bars = (1 until minOf(fft.size / 2, 33)).map { i ->
                        val real = fft[i * 2].toInt().toFloat()
                        val imag = fft[i * 2 + 1].toInt().toFloat()
                        ((kotlin.math.sqrt(real * real + imag * imag) / 48f).coerceIn(0f, 1f))
                    }
                    mainHandler.post { update(deck) { it.copy(spectrum = bars) } }
                }
            }, Visualizer.getMaxCaptureRate() / 2, false, true)
            visualizer.enabled = true
            visualizers[deck] = visualizer
            true
        }.getOrDefault(false)
    }

    fun stopVisualizer(deck: String) {
        runCatching { visualizers.remove(deck)?.let { it.enabled = false; it.release() } }
        update(deck) { it.copy(spectrum = emptyList()) }
    }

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
            val duration = player.duration.coerceAtLeast(0L)
            val start = player.currentPosition.coerceAtLeast(0L).coerceAtMost(duration)
            val end = if (duration > 0L) (start + 4000L).coerceAtMost(duration) else start + 4000L
            if (end <= start) {
                update(deck) { it.copy(error = "Move playback earlier to set a loop") }
                return
            }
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
        if (band !in setOf("LOW", "MID", "HIGH")) return
        eqValues.getOrPut(deck) { mutableMapOf("LOW" to 0f, "MID" to 0f, "HIGH" to 0f) }[band] = normalized.coerceIn(-1f, 1f)
        applyEqCurve(deck)
    }

    fun setFilter(deck: String, normalized: Float) {
        filterValues[deck] = normalized.coerceIn(-1f, 1f)
        applyEqCurve(deck)
    }

    private fun applyEqCurve(deck: String) {
        val eq = equalizers[deck] ?: return
        runCatching {
            val count = eq.numberOfBands.toInt()
            if (count <= 0) return
            val range = eq.bandLevelRange
            val values = eqValues.getOrPut(deck) { mutableMapOf("LOW" to 0f, "MID" to 0f, "HIGH" to 0f) }
            val filter = filterValues[deck] ?: 0f
            for (i in 0 until count) {
                val hz = (eq.getCenterFreq(i.toShort()) / 1000f).coerceAtLeast(1f)
                val lowWeight = (1f - (kotlin.math.ln(hz / 80f) / kotlin.math.ln(500f / 80f)).coerceIn(0f, 1f))
                val highWeight = ((kotlin.math.ln(hz / 1500f) / kotlin.math.ln(12000f / 1500f)).coerceIn(0f, 1f))
                val midWeight = (1f - lowWeight - highWeight).coerceAtLeast(0f)
                val weightSum = (lowWeight + midWeight + highWeight).coerceAtLeast(0.001f)
                val low = values["LOW"] ?: 0f
                val mid = values["MID"] ?: 0f
                val high = values["HIGH"] ?: 0f
                val eqGain = (low * lowWeight + mid * midWeight + high * highWeight) / weightSum
                val filterCut = when {
                    filter > 0f -> filter * (1f - (hz / 1800f).coerceIn(0f, 1f))
                    filter < 0f -> -filter * ((hz - 500f) / 6000f).coerceIn(0f, 1f)
                    else -> 0f
                }
                val normalized = (eqGain - filterCut).coerceIn(-1f, 1f)
                val level = (range[0] + (normalized + 1f) / 2f * (range[1] - range[0])).toInt().toShort()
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
        visualizers.values.forEach { runCatching { it.enabled = false; it.release() } }
        visualizers.clear()
        analysisExecutor.shutdownNow()
        players.values.forEach { it.release() }
    }

    private inline fun update(deck: String, transform: (DeckPlaybackState) -> DeckPlaybackState) {
        states[deck] = transform(states[deck] ?: DeckPlaybackState())
    }
}

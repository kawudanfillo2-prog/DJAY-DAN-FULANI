package com.djaydanfulani

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player.REPEAT_MODE_OFF
import androidx.media3.common.Player.REPEAT_MODE_ONE
import androidx.media3.exoplayer.ExoPlayer
import androidx.compose.runtime.mutableStateMapOf

/**
 * First real playback layer: four independent Media3 players.
 * This is not yet the planned low-latency PCM/Oboe mixer.
 */
data class DeckPlaybackState(
    val title: String = "No track loaded",
    val isReady: Boolean = false,
    val isPlaying: Boolean = false,
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val error: String? = null,
    val pitchPercent: Float = 0f,
    val loopEnabled: Boolean = false
)

class FourDeckAudioEngine(context: Context) {
    private val appContext = context.applicationContext
    private val players: Map<String, ExoPlayer> = listOf("A", "B", "C", "D").associateWith {
        ExoPlayer.Builder(appContext).build()
    }
    val states = mutableStateMapOf<String, DeckPlaybackState>().apply {
        listOf("A", "B", "C", "D").forEach { put(it, DeckPlaybackState()) }
    }
    private val channelGains = mutableMapOf("A" to 1f, "B" to 1f, "C" to 1f, "D" to 1f)
    private var masterGain = 1f
    private var crossfader = 0f
    private val cuePoints = mutableMapOf<String, Long>()
    private val hotCues = mutableMapOf<String, MutableMap<Int, Long>>()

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

    fun load(deck: String, uri: Uri, displayName: String) {
        val player = players[deck] ?: return
        cuePoints.remove(deck)
        hotCues.remove(deck)
        update(deck) { DeckPlaybackState(title = displayName) }
        player.stop()
        player.clearMediaItems()
        player.setMediaItem(MediaItem.fromUri(uri))
        player.prepare()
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
        val enabled = player.repeatMode != REPEAT_MODE_ONE
        player.repeatMode = if (enabled) REPEAT_MODE_ONE else REPEAT_MODE_OFF
        update(deck) { it.copy(loopEnabled = enabled) }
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
        players.values.forEach { it.release() }
    }

    private inline fun update(deck: String, transform: (DeckPlaybackState) -> DeckPlaybackState) {
        states[deck] = transform(states[deck] ?: DeckPlaybackState())
    }
}

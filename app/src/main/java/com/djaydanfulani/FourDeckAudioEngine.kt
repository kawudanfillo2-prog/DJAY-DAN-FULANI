package com.djaydanfulani

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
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
    val error: String? = null
)

class FourDeckAudioEngine(context: Context) {
    private val appContext = context.applicationContext
    private val players: Map<String, ExoPlayer> = listOf("A", "B", "C", "D").associateWith {
        ExoPlayer.Builder(appContext).build()
    }
    val states = mutableStateMapOf<String, DeckPlaybackState>().apply {
        listOf("A", "B", "C", "D").forEach { put(it, DeckPlaybackState()) }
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

    fun setVolume(deck: String, volume: Float) {
        players[deck]?.volume = volume.coerceIn(0f, 1f)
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

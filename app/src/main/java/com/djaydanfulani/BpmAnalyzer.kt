package com.djaydanfulani

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.nio.ByteOrder
import kotlin.math.sqrt

/**
 * Offline BPM estimate from decoded audio. Uses short-time RMS onset strength
 * and autocorrelation; it reports an estimate, not a guaranteed beat grid.
 */
data class BpmAnalysis(val bpm: Float, val waveform: List<Float>)

object BpmAnalyzer {
    fun analyze(context: Context, uri: Uri): BpmAnalysis? {
        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)
            var track = -1
            var inputFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                if (f.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) {
                    track = i
                    inputFormat = f
                    break
                }
            }
            if (track < 0 || inputFormat == null) return null
            extractor.selectTrack(track)
            val mime = inputFormat.getString(MediaFormat.KEY_MIME) ?: return null
            val sampleRate = inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val channels = inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
            decoder = MediaCodec.createDecoderByType(mime)
            decoder.configure(inputFormat, null, null, 0)
            decoder.start()

            val frameSize = (sampleRate / 100).coerceAtLeast(1)
            val envelope = ArrayList<Float>(12000)
            var frameEnergy = 0.0
            var frameSamples = 0
            var inputDone = false
            var outputDone = false
            val info = MediaCodec.BufferInfo()
            var decodedSamples = 0L

            while (!outputDone && decodedSamples < sampleRate * 180L) {
                if (!inputDone) {
                    val inIndex = decoder.dequeueInputBuffer(10000)
                    if (inIndex >= 0) {
                        val buffer = decoder.getInputBuffer(inIndex) ?: continue
                        val size = extractor.readSampleData(buffer, 0)
                        if (size < 0) {
                            decoder.queueInputBuffer(inIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            decoder.queueInputBuffer(inIndex, 0, size, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                val outIndex = decoder.dequeueOutputBuffer(info, 10000)
                if (outIndex >= 0) {
                    val out = decoder.getOutputBuffer(outIndex)
                    if (out != null && info.size > 0) {
                        out.position(info.offset)
                        out.limit(info.offset + info.size)
                        val pcm = out.slice().order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                        while (pcm.remaining() >= channels) {
                            var sum = 0.0
                            repeat(channels) { sum += pcm.get().toDouble() / 32768.0 }
                            val mono = sum / channels
                            frameEnergy += mono * mono
                            frameSamples++
                            decodedSamples++
                            if (frameSamples >= frameSize) {
                                envelope.add(sqrt(frameEnergy / frameSamples).toFloat())
                                frameEnergy = 0.0
                                frameSamples = 0
                            }
                        }
                    }
                    decoder.releaseOutputBuffer(outIndex, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outputDone = true
                } else if (outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    // Decoder may negotiate a different PCM format; this estimator expects PCM16.
                }
            }
            if (envelope.size < 500) return null
            val onset = FloatArray(envelope.size)
            for (i in 1 until envelope.size) onset[i] = (envelope[i] - envelope[i - 1]).coerceAtLeast(0f)
            val mean = onset.average().toFloat()
            for (i in onset.indices) onset[i] = (onset[i] - mean).coerceAtLeast(0f)

            var bestLag = 0
            var bestScore = Double.NEGATIVE_INFINITY
            val minLag = 25
            val maxLag = 120
            for (lag in minLag..maxLag) {
                var xy = 0.0
                var xx = 0.0
                var yy = 0.0
                val end = minOf(onset.size - lag, 12000)
                for (i in 0 until end) {
                    val a = onset[i].toDouble()
                    val b = onset[i + lag].toDouble()
                    xy += a * b
                    xx += a * a
                    yy += b * b
                }
                val score = if (xx > 0.0 && yy > 0.0) xy / sqrt(xx * yy) else 0.0
                if (score > bestScore) { bestScore = score; bestLag = lag }
            }
            if (bestLag == 0 || bestScore < 0.04) return null
            val maxEnvelope = envelope.maxOrNull()?.coerceAtLeast(0.0001f) ?: 0.0001f
            val waveform = (0 until 64).map { bin ->
                val start = bin * envelope.size / 64
                val end = ((bin + 1) * envelope.size / 64).coerceAtLeast(start + 1).coerceAtMost(envelope.size)
                val peak = (start until end).maxOfOrNull { envelope[it] } ?: 0f
                (peak / maxEnvelope).coerceIn(0.04f, 1f)
            }
            return BpmAnalysis((6000f / bestLag).coerceIn(50f, 240f), waveform)
        } catch (_: Exception) {
            return null
        } finally {
            runCatching { decoder?.stop() }
            runCatching { decoder?.release() }
            runCatching { extractor.release() }
        }
    }
}

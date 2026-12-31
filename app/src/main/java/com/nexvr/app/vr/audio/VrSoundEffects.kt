package com.nexvr.app.vr.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight procedural WebAudio-style synthesizer for crisp VR game SFX
 * using short 16-bit PCM bursts on a background audio dispatcher.
 */
class VrSoundEffects {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    var enabled: Boolean = true

    @Volatile
    var volume: Float = 0.85f

    fun playMenuClick() = playTone(freqStart = 620f, freqEnd = 860f, durationMs = 45, gain = 0.25f)

    fun playSwordSlice(combo: Int = 1) {
        val base = 420f + (combo.coerceIn(1, 6) * 75f)
        playSweepWithNoise(freqStart = base * 1.4f, freqEnd = base * 0.65f, durationMs = 95, noiseMix = 0.35f, gain = 0.42f)
    }

    fun playBombBuzz() = playTone(freqStart = 170f, freqEnd = 85f, durationMs = 260, gain = 0.55f)

    fun playLaserShot() = playTone(freqStart = 980f, freqEnd = 260f, durationMs = 85, gain = 0.34f)

    fun playZombieHit() = playTone(freqStart = 320f, freqEnd = 520f, durationMs = 70, gain = 0.38f)

    fun playPlayerHurt() = playTone(freqStart = 210f, freqEnd = 110f, durationMs = 190, gain = 0.48f)

    fun playKick() = playTone(freqStart = 190f, freqEnd = 65f, durationMs = 110, gain = 0.55f)

    fun playGoalCheer() {
        playTone(freqStart = 523.25f, freqEnd = 783.99f, durationMs = 210, gain = 0.40f)
    }

    fun playWhistle() = playTone(freqStart = 2350f, freqEnd = 2420f, durationMs = 150, gain = 0.24f)

    fun playBatHit(boundary: Boolean) {
        if (boundary) {
            playTone(freqStart = 440f, freqEnd = 880f, durationMs = 150, gain = 0.45f)
        } else {
            playTone(freqStart = 360f, freqEnd = 190f, durationMs = 85, gain = 0.42f)
        }
    }

    fun playWicketFall() = playTone(freqStart = 340f, freqEnd = 120f, durationMs = 240, gain = 0.48f)

    private fun playTone(
        freqStart: Float,
        freqEnd: Float,
        durationMs: Int,
        gain: Float
    ) = playSweepWithNoise(freqStart, freqEnd, durationMs, noiseMix = 0f, gain = gain)

    private fun playSweepWithNoise(
        freqStart: Float,
        freqEnd: Float,
        durationMs: Int,
        noiseMix: Float,
        gain: Float
    ) {
        if (!enabled || volume <= 0.02f) return
        val effGain = (gain * volume).coerceIn(0f, 0.8f)
        scope.launch {
            runCatching {
                val sampleRate = 22050
                val count = ((sampleRate * durationMs) / 1000).coerceAtLeast(256)
                val pcm = ShortArray(count)
                var phase = 0.0
                for (i in 0 until count) {
                    val t = i.toFloat() / count.toFloat()
                    val freq = freqStart + (freqEnd - freqStart) * t
                    phase += (2.0 * PI * freq) / sampleRate
                    val env = exp(-4.2f * t)
                    val tone = sin(phase).toFloat()
                    val noise = if (noiseMix > 0f) (Random.nextFloat() * 2f - 1f) * noiseMix else 0f
                    val sample = ((tone * (1f - noiseMix) + noise) * env * effGain).coerceIn(-0.98f, 0.98f)
                    pcm[i] = (sample * Short.MAX_VALUE).toInt().toShort()
                }
                val bufBytes = count * 2
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(bufBytes)
                    .build()
                track.write(pcm, 0, count)
                track.setNotificationMarkerPosition(count)
                track.setPlaybackPositionUpdateListener(object : AudioTrack.OnPlaybackPositionUpdateListener {
                    override fun onMarkerReached(t: AudioTrack?) {
                        runCatching { t?.release() }
                    }
                    override fun onPeriodicNotification(t: AudioTrack?) = Unit
                })
                track.play()
            }
        }
    }

    fun release() {
        scope.cancel()
    }
}

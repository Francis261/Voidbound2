package com.example.voidbound.engine.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.voidbound.engine.world.PlanetType
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Procedural real-time 3D stereo audio engine using Android AudioTrack.
 * Synthesizes atmospheric dark wind/void ambience per planet, footsteps,
 * lamp hum/flare, treasure chimes, portal activation resonance, door transitions,
 * light-pulse discharges, and stereo-panned creature cues outside the lamp's range.
 */
class VoidAudioEngine {

    private class OneShot(
        val type: SoundEvent,
        var elapsed: Float = 0f,
        val duration: Float,
        val pan: Float = 0f, // -1 left .. +1 right
        val gain: Float = 1f,
    )

    enum class SoundEvent {
        FOOTSTEP, JUMP, LAMP_CLICK, PULSE, COLLECT, RUNE_SOLVED, DOOR_TRANSITION, PORTAL_TRAVEL, HIT_DAMAGE, ENEMY_GROWL, ENEMY_DEATH
    }

    @Volatile private var running = false
    @Volatile private var muted = false
    @Volatile private var volume = 0.65f
    @Volatile private var baseDroneFreq = 54f
    @Volatile private var interiorMuffle = 1f
    private var thread: Thread? = null
    private val activeEvents = CopyOnWriteArrayList<OneShot>()
    private val sampleRate = 22050

    fun setSettings(vol: Float, isMuted: Boolean) {
        volume = vol.coerceIn(0f, 1f)
        muted = isMuted
    }

    fun setEnvironment(planet: PlanetType, isInterior: Boolean) {
        baseDroneFreq = when (planet) {
            PlanetType.FORGOTTEN_FRONTIER -> 52f
            PlanetType.HOLLOW_DEPTHS -> 44f
            PlanetType.LOST_CIVILIZATION -> 62f
            PlanetType.DEMONIC_REALM -> 38f
        }
        interiorMuffle = if (isInterior) 0.55f else 1.0f
    }

    fun play(event: SoundEvent, pan: Float = 0f, gain: Float = 1f) {
        if (muted || volume <= 0.01f) return
        val dur = when (event) {
            SoundEvent.FOOTSTEP -> 0.11f
            SoundEvent.JUMP -> 0.18f
            SoundEvent.LAMP_CLICK -> 0.09f
            SoundEvent.PULSE -> 0.55f
            SoundEvent.COLLECT -> 0.65f
            SoundEvent.RUNE_SOLVED -> 0.95f
            SoundEvent.DOOR_TRANSITION -> 0.50f
            SoundEvent.PORTAL_TRAVEL -> 1.15f
            SoundEvent.HIT_DAMAGE -> 0.34f
            SoundEvent.ENEMY_GROWL -> 0.75f
            SoundEvent.ENEMY_DEATH -> 0.48f
        }
        if (activeEvents.size < 12) {
            activeEvents.add(OneShot(event, 0f, dur, pan.coerceIn(-1f, 1f), gain.coerceIn(0.05f, 1.2f)))
        }
    }

    fun start() {
        if (running) return
        running = true
        thread = Thread({ runAudioLoop() }, "VoidAudioThread").apply {
            isDaemon = true
            start()
        }
    }

    fun stop() {
        running = false
        thread?.interrupt()
        thread = null
        activeEvents.clear()
    }

    private fun runAudioLoop() {
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(2048)

        val track = try {
            AudioTrack.Builder()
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
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (_: Throwable) {
            return
        }

        val chunkFrames = 512
        val pcm = ShortArray(chunkFrames * 2)
        val dt = 1f / sampleRate
        var time = 0.0
        var windLp = 0f
        val rng = Random(13)

        try {
            track.play()
            while (running) {
                val master = if (muted) 0f else volume * 0.42f
                for (i in 0 until chunkFrames) {
                    val t = time.toFloat()
                    // Atmospheric wind + low void harmonic drone
                    val noise = (rng.nextFloat() * 2f - 1f)
                    windLp += (noise - windLp) * (0.015f * interiorMuffle)
                    val lfo = 0.55f + 0.45f * sin(t * 0.27f)
                    val drone = (sin(2.0 * PI * baseDroneFreq * time) * 0.16 +
                        sin(2.0 * PI * (baseDroneFreq * 1.498) * time) * 0.07 +
                        sin(2.0 * PI * (baseDroneFreq * 2.01) * time) * 0.04).toFloat()

                    var left = (drone + windLp * 0.28f * lfo) * 0.48f
                    var right = (drone + windLp * 0.28f * (1.1f - lfo)) * 0.48f

                    // Mix active spatial one-shots
                    var eIdx = 0
                    while (eIdx < activeEvents.size) {
                        val ev = activeEvents[eIdx]
                        val p = ev.elapsed / ev.duration
                        if (p >= 1f) {
                            activeEvents.remove(ev)
                            continue
                        }
                        val s = synthesizeEvent(ev.type, ev.elapsed, p, noise) * ev.gain
                        val panAngle = ((ev.pan + 1f) * 0.5f) * (PI.toFloat() * 0.5f)
                        left += s * kotlin.math.cos(panAngle)
                        right += s * kotlin.math.sin(panAngle)
                        ev.elapsed += dt
                        eIdx++
                    }

                    pcm[i * 2] = (left * master * 32767f).toInt().coerceIn(-32767, 32767).toShort()
                    pcm[i * 2 + 1] = (right * master * 32767f).toInt().coerceIn(-32767, 32767).toShort()
                    time += dt
                }
                track.write(pcm, 0, pcm.size)
            }
        } catch (_: Throwable) {
            // Audio thread interrupted cleanly on pause/destroy
        } finally {
            try {
                track.stop()
                track.release()
            } catch (_: Throwable) {
            }
        }
    }

    private fun synthesizeEvent(type: SoundEvent, t: Float, p: Float, noise: Float): Float {
        val env = (1f - p)
        return when (type) {
            SoundEvent.FOOTSTEP -> (noise * 0.35f + sin(t * 2f * PI.toFloat() * (95f - p * 40f)) * 0.4f) * env * env * 0.55f
            SoundEvent.JUMP -> sin(t * 2f * PI.toFloat() * (140f + p * 160f)) * env * 0.35f
            SoundEvent.LAMP_CLICK -> (noise * 0.6f + sin(t * 2f * PI.toFloat() * 880f) * 0.4f) * env * env * 0.5f
            SoundEvent.PULSE -> {
                val freq = 420f * (1f - p * 0.78f)
                (sin(t * 2f * PI.toFloat() * freq) * 0.65f + sin(t * 2f * PI.toFloat() * freq * 1.5f) * 0.25f) * env * 0.75f
            }
            SoundEvent.COLLECT -> {
                val f1 = if (p < 0.35f) 587f else 880f
                val f2 = if (p < 0.35f) 880f else 1175f
                (sin(t * 2f * PI.toFloat() * f1) * 0.45f + sin(t * 2f * PI.toFloat() * f2) * 0.35f) * env * 0.52f
            }
            SoundEvent.RUNE_SOLVED -> {
                val shimmer = sin(t * 2f * PI.toFloat() * 392f) + sin(t * 2f * PI.toFloat() * 587f) + sin(t * 2f * PI.toFloat() * 784f)
                shimmer * 0.22f * env * (0.6f + 0.4f * sin(t * 22f))
            }
            SoundEvent.DOOR_TRANSITION -> (noise * 0.35f + sin(t * 2f * PI.toFloat() * (110f - p * 55f)) * 0.45f) * sin(p * PI.toFloat()) * 0.55f
            SoundEvent.PORTAL_TRAVEL -> {
                val sweep = 120f + sin(p * PI.toFloat()) * 420f
                (sin(t * 2f * PI.toFloat() * sweep) * 0.5f + sin(t * 2f * PI.toFloat() * sweep * 1.5f) * 0.35f) * sin(p * PI.toFloat()) * 0.65f
            }
            SoundEvent.HIT_DAMAGE -> (noise * 0.5f + sin(t * 2f * PI.toFloat() * (130f - p * 85f)) * 0.7f) * env * 0.75f
            SoundEvent.ENEMY_GROWL -> {
                val mod = 68f + sin(t * 38f) * 18f - p * 18f
                (sin(t * 2f * PI.toFloat() * mod) * 0.5f + noise * 0.25f) * sin(p * PI.toFloat()) * 0.55f
            }
            SoundEvent.ENEMY_DEATH -> (noise * 0.45f + sin(t * 2f * PI.toFloat() * (240f - p * 190f)) * 0.5f) * env * 0.55f
        }
    }
}

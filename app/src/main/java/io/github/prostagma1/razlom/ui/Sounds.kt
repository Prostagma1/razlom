package io.github.prostagma1.razlom.ui

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.runtime.staticCompositionLocalOf
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/** Звук события. Ноты заданы как «частота, начало и длительность в секундах». */
enum class Sound(internal val notes: List<Note>, internal val noise: Float = 0f) {
    HIT(listOf(Note(150f, 0f, 0.14f)), noise = 0.5f),
    CRIT(listOf(Note(110f, 0f, 0.2f), Note(880f, 0.04f, 0.3f)), noise = 0.6f),
    HEAL(listOf(Note(523f, 0f, 0.2f), Note(659f, 0.09f, 0.25f))),
    ASK(listOf(Note(440f, 0f, 0.1f), Note(554f, 0.09f, 0.14f))),
    RIGHT(listOf(Note(659f, 0f, 0.14f), Note(784f, 0.08f, 0.14f), Note(1047f, 0.16f, 0.3f))),
    WRONG(listOf(Note(294f, 0f, 0.18f), Note(220f, 0.14f, 0.3f))),
    WIN(listOf(Note(523f, 0f, 0.2f), Note(659f, 0.13f, 0.2f), Note(784f, 0.26f, 0.2f), Note(1047f, 0.39f, 0.5f))),
    LOSE(listOf(Note(330f, 0f, 0.3f), Note(262f, 0.24f, 0.3f), Note(196f, 0.48f, 0.6f)));

    internal data class Note(val hz: Float, val at: Float, val length: Float)
}

/**
 * Звуки синтезируются на лету: ни одного аудиофайла в проекте нет, поэтому
 * и вопросов о лицензиях на ассеты не возникает.
 */
class SoundPlayer(private val enabled: () -> Boolean) {
    private val tracks = mutableMapOf<Sound, AudioTrack>()

    /** Звук — украшение: если устройство его не отдаёт, игра идёт дальше молча. */
    fun play(sound: Sound) {
        if (!enabled()) return
        runCatching {
            val track = tracks.getOrPut(sound) { build(render(sound)) }
            if (track.playState != AudioTrack.PLAYSTATE_STOPPED) track.stop()
            track.reloadStaticData()
            track.play()
        }
    }

    fun release() {
        tracks.values.forEach { it.release() }
        tracks.clear()
    }

    private fun render(sound: Sound): ShortArray {
        val length = sound.notes.maxOf { it.at + it.length }
        val rng = Random(1)
        return ShortArray((length * RATE).toInt()) { i ->
            val t = i.toFloat() / RATE
            var v = 0.0
            for (note in sound.notes) {
                val local = t - note.at
                if (local < 0f || local > note.length) continue
                // Быстрая атака и плавный спад до нуля к концу ноты — без щелчков.
                val envelope = minOf(local / 0.005f, 1f) *
                    exp(-4.0 * local / note.length) * (1f - local / note.length)
                val phase = 2 * PI * note.hz * local
                v += envelope * (sin(phase) + 0.3 * sin(2 * phase))
            }
            if (sound.noise > 0f) v += sound.noise * (rng.nextFloat() * 2 - 1) * exp(-30.0 * t)
            (v * 0.4 * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun build(samples: ShortArray): AudioTrack = AudioTrack.Builder()
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .setAudioFormat(
            AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(RATE)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build(),
        )
        .setTransferMode(AudioTrack.MODE_STATIC)
        .setBufferSizeInBytes(samples.size * 2)
        .build()
        .apply { write(samples, 0, samples.size) }

    private companion object {
        const val RATE = 22050
    }
}

val LocalSounds = staticCompositionLocalOf { SoundPlayer { false } }

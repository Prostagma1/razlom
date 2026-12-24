package io.github.prostagma1.razlom.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.prostagma1.razlom.game.BattleState
import io.github.prostagma1.razlom.game.Combatant
import io.github.prostagma1.razlom.game.Dice
import io.github.prostagma1.razlom.game.Intuition
import io.github.prostagma1.razlom.game.Prediction
import io.github.prostagma1.razlom.game.RiskBand
import io.github.prostagma1.razlom.ui.LocalSounds
import io.github.prostagma1.razlom.ui.Sound
import io.github.prostagma1.razlom.ui.theme.Blood
import io.github.prostagma1.razlom.ui.theme.Bone
import io.github.prostagma1.razlom.ui.theme.Ember
import io.github.prostagma1.razlom.ui.theme.Gold
import io.github.prostagma1.razlom.ui.theme.Ink
import io.github.prostagma1.razlom.ui.theme.InkLine
import io.github.prostagma1.razlom.ui.theme.InkRaised
import io.github.prostagma1.razlom.ui.theme.Moss
import io.github.prostagma1.razlom.ui.theme.Steel
import kotlin.math.pow
import kotlin.math.roundToInt

/** Удар, который ждёт прогноза. */
data class PendingStrike(
    val target: Combatant,
    val withSkill: Boolean,
    val forecast: BattleState.Forecast,
)

/**
 * Вопрос перед ударом и разбор ответа. Окно лежит поверх поля и не сдвигает
 * его. [onStrike] получает готовый прогноз или null, если игрок от него отказался.
 */
@Composable
fun RiskDialog(
    strike: PendingStrike,
    rerollOnes: Boolean,
    critMultiplier: Int,
    onPredict: (RiskBand?, Double) -> Prediction,
    onStrike: (Prediction?) -> Unit,
) {
    val sounds = LocalSounds.current
    var elapsed by remember(strike) { mutableDoubleStateOf(0.0) }
    var result by remember(strike) { mutableStateOf<Prediction?>(null) }

    fun answer(guess: RiskBand?) {
        if (result != null) return
        val p = onPredict(guess, elapsed)
        result = p
        sounds.play(if (p.exact) Sound.RIGHT else Sound.WRONG)
    }

    LaunchedEffect(strike) {
        sounds.play(Sound.ASK)
        val start = withFrameNanos { it }
        while (result == null) {
            withFrameNanos { now -> elapsed = (now - start) / 1e9 }
            if (elapsed >= Intuition.TIME_LIMIT) answer(null)
        }
    }

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(InkRaised)
                .border(1.dp, InkLine, RoundedCornerShape(16.dp))
                .animateContentSize()
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val answered = result
            if (answered == null) {
                Question(strike, critMultiplier, elapsed)
                Spacer(Modifier.height(12.dp))
                RiskBand.entries.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { band ->
                            Button(
                                onClick = { answer(band) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = InkLine, contentColor = Bone),
                                modifier = Modifier.weight(1f),
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(band.label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                    Text(band.range, style = MaterialTheme.typography.labelSmall, color = Ember)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }
                TextButton(onClick = { onStrike(null) }) {
                    Text("Бить без прогноза", color = Steel)
                }
            } else {
                Verdict(strike, answered, rerollOnes)
                Spacer(Modifier.height(14.dp))
                Button(onClick = { onStrike(answered) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Бросить кости")
                }
            }
        }
    }
}

@Composable
private fun Question(strike: PendingStrike, critMultiplier: Int, elapsed: Double) {
    val target = strike.target
    val left = (1 - elapsed / Intuition.TIME_LIMIT).coerceIn(0.0, 1.0).toFloat()
    Text("Убьёт ли этот удар?", style = MaterialTheme.typography.titleLarge, color = Ember)
    Spacer(Modifier.height(6.dp))
    Text(
        buildString {
            append("${target.type.name}: ${target.hp} HP")
            if (target.shield > 0) append(" + щит ${target.shield}")
        },
        style = MaterialTheme.typography.titleMedium,
        color = Bone,
    )
    Text(
        "Бросок ${strike.forecast.dice} · обычный урон " +
            "${strike.forecast.plainMin + strike.forecast.absorbed.coerceAtMost(target.shield)}" +
            "…${strike.forecast.plainMax + strike.forecast.absorbed.coerceAtMost(target.shield)}" +
            "\nВсе грани на максимуме — крит ×$critMultiplier",
        style = MaterialTheme.typography.bodySmall,
        color = Steel,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(10.dp))
    LinearProgressIndicator(
        progress = { left },
        modifier = Modifier.fillMaxWidth(),
        color = if (left > 0.3f) Ember else Blood,
        trackColor = Ink,
        drawStopIndicator = {},
    )
}

@Composable
private fun Verdict(strike: PendingStrike, p: Prediction, rerollOnes: Boolean) {
    Text(
        when {
            p.exact -> "Точный прогноз!"
            p.guess == null -> "Время вышло"
            p.guess > p.actual -> "Шанс завышен"
            else -> "Шанс занижен"
        },
        style = MaterialTheme.typography.titleLarge,
        color = if (p.exact) Moss else Blood,
    )
    Spacer(Modifier.height(6.dp))
    Text(
        "Настоящий шанс — ${(p.chance * 100).roundToInt()}%",
        style = MaterialTheme.typography.titleMedium,
        color = Bone,
    )
    combinations(strike.forecast.dice)?.takeIf { !rerollOnes }?.let { total ->
        Text(
            "Подходящих бросков: ${(p.chance * total).roundToInt()} из $total",
            style = MaterialTheme.typography.bodySmall,
            color = Steel,
        )
    }
    Spacer(Modifier.height(10.dp))
    Text(
        buildString {
            append("+${p.points} очков")
            if (p.fast) append(" · быстро")
            if (p.streak > 1) append(" · серия ${p.streak} 🔥")
        },
        style = MaterialTheme.typography.titleMedium,
        color = Gold,
        fontWeight = FontWeight.Bold,
    )
    p.find?.let { Bonus("🎁 Находка за серию: ${it.text}") }
    p.rankUp?.let { Bonus("⬆ Новое звание: ${it.title}") }
    p.opened.forEach { Bonus("${it.glyph} Достижение: ${it.title}") }
}

@Composable
private fun Bonus(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = Ember,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 4.dp),
    )
}

/** Сколько всего разных бросков у этих костей: у 2к4 — шестнадцать. */
private fun combinations(dice: String): Int? =
    Dice.parse(dice)?.takeIf { it.count > 0 }?.let { it.sides.toDouble().pow(it.count).toInt() }

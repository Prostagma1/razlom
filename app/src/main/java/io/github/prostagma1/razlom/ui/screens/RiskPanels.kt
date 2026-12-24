package io.github.prostagma1.razlom.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.prostagma1.razlom.game.Achievement
import io.github.prostagma1.razlom.game.Game
import io.github.prostagma1.razlom.game.Rank
import io.github.prostagma1.razlom.ui.theme.Bone
import io.github.prostagma1.razlom.ui.theme.Ember
import io.github.prostagma1.razlom.ui.theme.Gold
import io.github.prostagma1.razlom.ui.theme.Ink
import io.github.prostagma1.razlom.ui.theme.Steel
import kotlin.math.roundToInt

/** Меню: звание, точность за всё время, достижения и настройки прогнозов. */
@Composable
fun RiskPanel(game: Game) {
    val profile = game.profile
    val risk = profile.risk
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(12.dp),
    ) {
        Text("Чутьё на риск", style = MaterialTheme.typography.titleSmall, color = Ember)
        Spacer(Modifier.height(6.dp))
        Text(
            "Перед ударом с неясным исходом оцените шанс. Очки дают за точность " +
                "оценки, а не за удачный бросок.",
            style = MaterialTheme.typography.labelMedium,
            color = Steel,
        )
        Spacer(Modifier.height(10.dp))
        RankBar(risk.points, risk.points.toFloat())
        if (risk.asked > 0) {
            Text(
                "Прогнозов: ${risk.asked} · точность: ${risk.accuracy}% · лучшая серия: ${risk.bestStreak}",
                style = MaterialTheme.typography.labelMedium,
                color = Steel,
                modifier = Modifier.padding(top = 6.dp),
            )
        }

        Spacer(Modifier.height(12.dp))
        Text(
            "Достижения: ${profile.achievements.size} из ${Achievement.entries.size}",
            style = MaterialTheme.typography.labelLarge,
            color = Bone,
        )
        Achievement.entries.forEach { AchievementRow(it, it in profile.achievements) }

        Spacer(Modifier.height(8.dp))
        Setting("Спрашивать прогнозы", profile.askRisk, game::toggleRisk)
        Setting("Звук", profile.soundOn, game::toggleSound)
    }
}

/** Экран итогов: что забег показал о том, как игрок оценивает риск. */
@Composable
fun RiskSummary(game: Game) {
    val run = game.runRisk
    val total = game.profile.risk.points
    // Полоска доезжает от очков до забега к нынешним — награда видна в движении.
    val shown = remember { Animatable((total - run.points).toFloat()) }
    LaunchedEffect(Unit) { shown.animateTo(total.toFloat(), tween(1600, delayMillis = 500)) }

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            "+${run.points}",
            style = MaterialTheme.typography.displaySmall,
            color = Gold,
            fontWeight = FontWeight.Bold,
        )
        Text("очков чутья за забег", style = MaterialTheme.typography.labelMedium, color = Steel)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Figure("${run.exact} из ${run.asked}", "точных")
            Figure("${run.accuracy}%", "точность")
            Figure("${run.bestStreak}", "лучшая серия")
        }
        Spacer(Modifier.height(12.dp))
        RankBar(total, shown.value)
        Spacer(Modifier.height(12.dp))
        Text(
            run.advice,
            style = MaterialTheme.typography.bodyMedium,
            color = Bone,
            textAlign = TextAlign.Center,
        )
        if (game.runAchievements.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text("Новые достижения", style = MaterialTheme.typography.titleSmall, color = Ember)
            game.runAchievements.forEach { AchievementRow(it, true) }
        }
    }
}

@Composable
private fun RankBar(points: Int, shownPoints: Float) {
    val rank = Rank.of(shownPoints.roundToInt())
    val next = rank.next
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(rank.title, style = MaterialTheme.typography.labelLarge, color = Gold)
        Text(
            if (next == null) "$points" else "${shownPoints.roundToInt()} / ${next.from} · ${next.title}",
            style = MaterialTheme.typography.labelMedium,
            color = Steel,
        )
    }
    Spacer(Modifier.height(4.dp))
    LinearProgressIndicator(
        progress = { rank.progress(shownPoints.roundToInt()) },
        modifier = Modifier.fillMaxWidth(),
        color = Gold,
        trackColor = Ink,
        drawStopIndicator = {},
    )
}

@Composable
private fun Figure(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, color = Bone, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = Steel)
    }
}

@Composable
private fun AchievementRow(achievement: Achievement, open: Boolean) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(if (open) achievement.glyph else "🔒", style = MaterialTheme.typography.titleMedium)
        Column {
            Text(
                achievement.title,
                style = MaterialTheme.typography.labelLarge,
                color = if (open) Gold else Steel,
            )
            Text(achievement.hint, style = MaterialTheme.typography.labelSmall, color = Steel)
        }
    }
}

@Composable
private fun Setting(title: String, on: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.bodyMedium, color = Bone)
        Switch(checked = on, onCheckedChange = { onToggle() })
    }
}

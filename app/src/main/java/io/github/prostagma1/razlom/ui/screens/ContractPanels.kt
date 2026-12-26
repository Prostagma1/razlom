package io.github.prostagma1.razlom.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.prostagma1.razlom.game.Achievement
import io.github.prostagma1.razlom.game.Game
import io.github.prostagma1.razlom.game.Rank
import io.github.prostagma1.razlom.game.Tier
import io.github.prostagma1.razlom.ui.theme.Bone
import io.github.prostagma1.razlom.ui.theme.Gold
import io.github.prostagma1.razlom.ui.theme.InkLine
import io.github.prostagma1.razlom.ui.theme.InkRaised
import io.github.prostagma1.razlom.ui.theme.Steel
import kotlin.math.roundToInt

/** Меню: звание, итоги за всё время и достижения. */
@Composable
fun FamePanel(game: Game, modifier: Modifier = Modifier) {
    val profile = game.profile
    val stats = profile.contracts
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        RankBar(stats.points, stats.points.toFloat())

        Row(Modifier.fillMaxWidth()) {
            Figure("${profile.runsPlayed}", "забегов", Modifier.weight(1f))
            Figure("${profile.runsWon}", "побед", Modifier.weight(1f))
            Figure(
                if (stats.totalTaken == 0) "0" else "${stats.totalDone} из ${stats.totalTaken}",
                "контрактов",
                Modifier.weight(1f),
            )
            Figure("${stats.bestStreak}", "лучшая серия", Modifier.weight(1f))
        }

        Heading("Достижения: ${profile.achievements.size} из ${Achievement.entries.size}")
        Medals(profile.achievements)
    }
}

/** Все достижения в одну строку; под ней — за что даётся выбранное. */
@Composable
private fun Medals(opened: Set<Achievement>) {
    var picked by remember {
        mutableStateOf(Achievement.entries.firstOrNull { it !in opened } ?: Achievement.entries.first())
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Achievement.entries.forEach { item ->
            val open = item in opened
            Box(
                Modifier
                    .weight(1f)
                    .aspectRatio(1f)
                    .clip(CircleShape)
                    .background(if (open) Gold.copy(alpha = 0.2f) else InkRaised)
                    .border(2.dp, if (item == picked) Bone else Color.Transparent, CircleShape)
                    .clickable { picked = item }
                    .semantics { contentDescription = item.title + if (open) ", получено" else ", не получено" },
                contentAlignment = Alignment.Center,
            ) {
                Text(item.glyph, fontSize = 20.sp, modifier = Modifier.alpha(if (open) 1f else 0.3f))
            }
        }
    }
    Column {
        Text(
            picked.title,
            style = MaterialTheme.typography.titleSmall,
            color = if (picked in opened) Gold else Bone,
        )
        Text(
            picked.hint + if (picked in opened) " — получено" else "",
            style = MaterialTheme.typography.labelMedium,
            color = Steel,
        )
    }
}

/** Экран итогов: какие цели игрок ставил и что из них вышло. */
@Composable
fun ContractSummary(game: Game) {
    val run = game.runContracts
    val total = game.profile.contracts.points
    // Полоска доезжает от славы до забега к нынешней — награда видна в движении.
    val shown = remember { Animatable((total - run.points).toFloat()) }
    LaunchedEffect(Unit) { shown.animateTo(total.toFloat(), tween(1600, delayMillis = 500)) }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        RankBar(total, shown.value, gained = run.points)

        Row(Modifier.fillMaxWidth()) {
            Figure("${run.totalDone} из ${run.totalTaken}", "контрактов", Modifier.weight(1f))
            Figure("${run.bestStreak}", "лучшая серия", Modifier.weight(1f))
            Figure(
                if (run.gold > 0) "+${run.gold}" else "${run.gold}".replace('-', '−'),
                "золота с них",
                Modifier.weight(1f),
            )
        }

        Column(
            Modifier
                .fillMaxWidth()
                .clip(PanelShape)
                .background(InkRaised)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(run.advice, style = MaterialTheme.typography.bodyLarge, color = Bone)
            // Клетка на каждый взятый контракт: закрашена — выполнен.
            Tier.entries.filter { run.taken[it.ordinal] > 0 }.forEach { tier ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        tier.title,
                        style = MaterialTheme.typography.labelLarge,
                        color = tierColor(tier),
                        modifier = Modifier.weight(1f),
                    )
                    repeat(run.taken[tier.ordinal]) { i ->
                        val done = i < run.done[tier.ordinal]
                        Text(
                            if (done) "✓" else "✗",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (done) tierColor(tier) else Steel.copy(alpha = 0.6f),
                        )
                    }
                }
            }
        }

        if (game.runAchievements.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Heading("Новые достижения")
                game.runAchievements.forEach { item ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Sign(item.glyph, Gold)
                        Column {
                            Text(item.title, style = MaterialTheme.typography.titleSmall, color = Gold)
                            Text(item.hint, style = MaterialTheme.typography.labelMedium, color = Steel)
                        }
                    }
                }
            }
        }
    }
}

/** Звание и путь до следующего. Полоска показывает [shownPoints], а не итог сразу. */
@Composable
private fun RankBar(points: Int, shownPoints: Float, gained: Int = 0) {
    val now = shownPoints.roundToInt()
    val rank = Rank.of(now)
    val next = rank.next
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(rank.title, style = MaterialTheme.typography.titleLarge, color = Gold)
            Text(
                if (gained > 0) "$now славы, +$gained за забег" else "$points славы",
                style = MaterialTheme.typography.labelLarge,
                color = Bone,
            )
        }
        Meter(rank.progress(now), Gold)
        if (next != null) {
            Text(
                "До звания «${next.title}» осталось ${next.from - now}",
                style = MaterialTheme.typography.labelMedium,
                color = Steel,
            )
        }
    }
}

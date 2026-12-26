package io.github.prostagma1.razlom.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.prostagma1.razlom.game.Game
import io.github.prostagma1.razlom.game.Squad
import io.github.prostagma1.razlom.game.Squads
import io.github.prostagma1.razlom.ui.theme.Bone
import io.github.prostagma1.razlom.ui.theme.Display
import io.github.prostagma1.razlom.ui.theme.Ember
import io.github.prostagma1.razlom.ui.theme.InkLine
import io.github.prostagma1.razlom.ui.theme.InkRaised
import io.github.prostagma1.razlom.ui.theme.Moss
import io.github.prostagma1.razlom.ui.theme.Steel

@Composable
fun MenuScreen(game: Game, onContinue: () -> Unit, onStart: (Squad) -> Unit) {
    val squads = game.profile.squads
    var chosen by remember(squads.size) {
        mutableStateOf(squads.firstOrNull { it.id == game.lastSquad.id } ?: squads.first())
    }
    var askNew by remember { mutableStateOf(false) }

    if (askNew) {
        Confirm(
            title = "Начать новый забег?",
            text = "Прерванный забег сотрётся. Слава, достижения и открытия останутся.",
            yes = "Начать новый",
            no = "Оставить прежний",
            onYes = {
                askNew = false
                onStart(chosen)
            },
            onNo = { askNew = false },
        )
    }

    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            TextButton(onClick = game::toggleSound, modifier = Modifier.align(Alignment.End)) {
                Text(
                    if (game.profile.soundOn) "Звук включён" else "Звук выключен",
                    style = MaterialTheme.typography.labelLarge,
                    color = Steel,
                )
            }
            BrokenTitle()
            Text(
                "Проведите отряд через восемь переходов и убейте Пожирателя",
                style = MaterialTheme.typography.bodyLarge,
                color = Steel,
                modifier = Modifier.padding(top = 6.dp, bottom = 24.dp),
            )

            Heading("Кого поведёте", Modifier.padding(bottom = 8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Squads.all.forEach { squad ->
                    SquadRow(
                        squad = squad,
                        open = squad in squads,
                        selected = squad.id == chosen.id,
                        onPick = { chosen = squad },
                    )
                }
            }

            FamePanel(game, Modifier.padding(top = 28.dp, bottom = 24.dp))
        }

        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (game.hasSavedRun) {
                MainButton("Продолжить забег", Modifier.fillMaxWidth(), onClick = onContinue)
                QuietButton("Новый забег: ${chosen.name}", Modifier.fillMaxWidth()) { askNew = true }
            } else {
                MainButton("Начать забег: ${chosen.name}", Modifier.fillMaxWidth()) { onStart(chosen) }
            }
        }
    }
}

/** Название раскалывается один раз при входе — и так и остаётся расколотым. */
@Composable
private fun BrokenTitle() {
    val measurer = rememberTextMeasurer()
    val split = remember { Animatable(0f) }
    LaunchedEffect(Unit) { split.animateTo(1f, tween(700, delayMillis = 350, easing = FastOutSlowInEasing)) }

    Canvas(
        Modifier
            .fillMaxWidth()
            .height(132.dp)
            .semantics { contentDescription = "Разлом" },
    ) {
        // Кегль подбирается под ширину экрана: слово держит его от края до края.
        val probe = measurer.measure(
            "РАЗЛОМ",
            TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 40.sp),
        )
        val fit = minOf((size.width - 12.dp.toPx()) / probe.size.width, size.height * 0.95f / probe.size.height)
        val word = measurer.measure(
            "РАЗЛОМ",
            TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = (40 * fit).sp),
        )
        val top = (size.height - word.size.height) / 2f

        // Трещина идёт наискось между «З» и «Л».
        val x = word.getBoundingBox(3).left
        val crack = listOf(0.045f to 0f, -0.004f to 0.24f, 0.012f to 0.4f, -0.012f to 0.6f, -0.006f to 0.74f, -0.055f to 1f)
            .map { (dx, y) -> Offset(x + dx * word.size.width, y * size.height) }
        fun side(edge: Float) = Path().apply {
            moveTo(edge, -size.height)
            lineTo(crack.first().x, -size.height)
            crack.forEach { lineTo(it.x, it.y) }
            lineTo(crack.last().x, size.height * 2)
            lineTo(edge, size.height * 2)
            close()
        }

        val gap = 5.dp.toPx() * split.value
        val slip = 6.dp.toPx() * split.value
        val line = Path().apply {
            crack.forEachIndexed { i, p -> if (i == 0) moveTo(p.x + gap / 2, p.y) else lineTo(p.x + gap / 2, p.y) }
        }
        drawPath(line, Ember.copy(alpha = split.value), style = Stroke(2.dp.toPx(), join = StrokeJoin.Miter))
        clipPath(side(-size.width)) { drawText(word, Bone, Offset(-gap, top - slip)) }
        translate(left = gap * 2) {
            clipPath(side(size.width * 2)) { drawText(word, Bone, Offset(0f, top + slip)) }
        }
    }
}

@Composable
private fun SquadRow(squad: Squad, open: Boolean, selected: Boolean, onPick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(PanelShape)
            .background(if (open) InkRaised else Color.Transparent)
            .border(
                if (selected) 2.dp else 1.dp,
                if (selected) Ember else if (open) Color.Transparent else InkLine,
                PanelShape,
            )
            .selectable(selected = selected, enabled = open, onClick = onPick)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
            squad.members.forEach {
                Token(
                    it.glyph,
                    friendly = true,
                    size = 32.dp,
                    color = if (open) Moss else InkLine,
                    modifier = Modifier.border(
                        2.dp,
                        if (open) InkRaised else MaterialTheme.colorScheme.background,
                        CircleShape,
                    ),
                )
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                squad.name,
                style = MaterialTheme.typography.titleSmall,
                color = if (open) Bone else Steel,
            )
            Text(
                if (open) squad.hint else "Откроется, когда дойдёте до ${squad.requiredRow}-го перехода",
                style = MaterialTheme.typography.labelMedium,
                color = Steel,
            )
        }
    }
}

@Composable
fun EndScreen(
    title: String,
    subtitle: String,
    game: Game,
    onRestart: () -> Unit,
    onMenu: () -> Unit,
) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            Text(
                title,
                style = MaterialTheme.typography.headlineMedium,
                color = Bone,
                modifier = Modifier.padding(top = 24.dp),
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = Steel,
                modifier = Modifier.padding(top = 6.dp, bottom = 20.dp),
            )
            ContractSummary(game)

            if (game.unlocked.isNotEmpty()) {
                Heading("Открыто для новых забегов", Modifier.padding(top = 22.dp, bottom = 6.dp))
                Text(
                    game.unlocked.joinToString("\n"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Moss,
                )
            }
        }
        Column(
            Modifier.padding(top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MainButton("Ещё забег: ${game.lastSquad.name}", Modifier.fillMaxWidth(), onClick = onRestart)
            QuietButton("В меню", Modifier.fillMaxWidth(), onClick = onMenu)
        }
    }
}

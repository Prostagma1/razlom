package io.github.prostagma1.razlom.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import io.github.prostagma1.razlom.game.BattleState
import io.github.prostagma1.razlom.game.Combatant
import io.github.prostagma1.razlom.game.Contract
import io.github.prostagma1.razlom.game.Game
import io.github.prostagma1.razlom.game.Goal
import io.github.prostagma1.razlom.game.NodeKind
import io.github.prostagma1.razlom.game.Settlement
import io.github.prostagma1.razlom.game.Team
import io.github.prostagma1.razlom.game.Tier
import io.github.prostagma1.razlom.ui.LocalSounds
import io.github.prostagma1.razlom.ui.Sound
import io.github.prostagma1.razlom.ui.theme.Blood
import io.github.prostagma1.razlom.ui.theme.Bone
import io.github.prostagma1.razlom.ui.theme.Gold
import io.github.prostagma1.razlom.ui.theme.InkRaised
import io.github.prostagma1.razlom.ui.theme.Moss
import io.github.prostagma1.razlom.ui.theme.Steel

fun tierColor(tier: Tier) = when (tier) {
    Tier.CAUTIOUS -> Moss
    Tier.BOLD -> Gold
    Tier.DARING -> Blood
}

/** Перед боем: видно врагов и отряд, и игрок решает, какую цель он потянет. */
@Composable
fun ContractScreen(game: Game, battle: BattleState) {
    val sounds = LocalSounds.current
    val boss = game.currentKind == NodeKind.BOSS

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            Text(
                game.currentKind?.label.orEmpty(),
                style = MaterialTheme.typography.headlineSmall,
                color = Bone,
            )
            Text(
                "Сравните силы и возьмите контракт, который отряд потянет",
                style = MaterialTheme.typography.bodyMedium,
                color = Steel,
                modifier = Modifier.padding(top = 4.dp, bottom = 16.dp),
            )
            FoeRow(battle, marked = markedFoe(game.offers))
            Text(
                "против вас",
                style = MaterialTheme.typography.labelMedium,
                color = Steel,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
            )
            PartyBar(game.party)

            Column(
                Modifier.padding(top = 20.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                game.offers.forEach { offer ->
                    ContractCard(offer, boss) {
                        sounds.play(Sound.ASK)
                        game.signContract(offer)
                    }
                }
            }
        }
        QuietButton("В бой без контракта", Modifier.fillMaxWidth()) { game.signContract(null) }
    }
}

/** Кого из врагов просят убить первым — если такое условие есть. */
fun markedFoe(contracts: List<Contract>): Int? =
    contracts.flatMap { it.goals }.filterIsInstance<Goal.Hunt>().firstOrNull()?.unitId

@Composable
private fun FoeRow(battle: BattleState, marked: Int?) {
    var card by remember { mutableStateOf<Combatant?>(null) }
    card?.let { foe ->
        Dialog(onDismissRequest = { card = null }) { UnitCard(foe.facts(), onClose = { card = null }) }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        battle.units.filter { it.team == Team.ENEMY }.forEach { foe ->
            Column(
                Modifier
                    .weight(1f)
                    .clip(PanelShape)
                    .background(InkRaised)
                    .clickable { card = foe }
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Token(foe.type.glyph, friendly = false, size = 30.dp)
                Text(
                    (if (foe.id == marked) "★ " else "") + foe.type.name,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (foe.id == marked) Gold else Steel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text("${foe.hp} HP", style = MaterialTheme.typography.titleSmall, color = Bone)
                Text(
                    "урон ${foe.damage.min}–${foe.damage.max}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Steel,
                    maxLines = 1,
                )
            }
        }
    }
}

/** Лист контракта: срезанный угол отличает его от прочих панелей. */
private val SheetShape = CutCornerShape(topEnd = 18.dp)

@Composable
private fun ContractCard(contract: Contract, boss: Boolean, onSign: () -> Unit) {
    val tint = tierColor(contract.tier)
    Row(
        Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(SheetShape)
            .background(InkRaised)
            .clickable(onClick = onSign),
    ) {
        Spacer(
            Modifier
                .width(5.dp)
                .fillMaxHeight()
                .background(tint),
        )
        Column(
            Modifier
                .weight(1f)
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(contract.tier.title, style = MaterialTheme.typography.titleMedium, color = tint)
            contract.goals.forEach {
                Text(it.text, style = MaterialTheme.typography.bodyMedium, color = Bone)
            }
            Text(
                if (boss) "За срыв обнулится серия" else "За срыв удержат ${contract.penalty} золота",
                style = MaterialTheme.typography.labelMedium,
                color = Steel,
            )
        }
        Column(
            Modifier.padding(start = 4.dp, end = 20.dp, top = 12.dp, bottom = 12.dp),
            horizontalAlignment = Alignment.End,
        ) {
            // На боссе забег кончается, и золото уже не потратить — на кону только слава.
            if (!boss) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Coin(12.dp)
                    Text("+${contract.bonus}", style = MaterialTheme.typography.titleLarge, color = Gold)
                }
            }
            Text(
                "+${contract.tier.points} славы",
                style = MaterialTheme.typography.labelLarge,
                color = Bone,
            )
        }
    }
}

/** Строка контракта над полем. Высота постоянная, чтобы клетки не съезжали. */
@Composable
fun ContractStrip(contract: Contract, battle: BattleState) {
    val broken = contract.broken(battle)
    Text(
        if (broken) {
            "Контракт сорван"
        } else {
            "Контракт: " + contract.goals.joinToString(", ") { it.progress(battle) }
        },
        style = MaterialTheme.typography.labelLarge,
        color = if (broken) Blood else Gold,
        maxLines = 1,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 6.dp),
    )
}

/** Расчёт по контракту — над трофеями. */
@Composable
fun SettlementBanner(result: Settlement, modifier: Modifier = Modifier) {
    val sounds = LocalSounds.current
    LaunchedEffect(result) { sounds.play(if (result.success) Sound.RIGHT else Sound.WRONG) }

    Column(
        modifier
            .fillMaxWidth()
            .clip(SheetShape)
            .background((if (result.success) Moss else Blood).copy(alpha = 0.16f))
            .padding(16.dp),
    ) {
        Text(
            if (result.success) "Контракт выполнен" else "Контракт сорван",
            style = MaterialTheme.typography.titleLarge,
            color = if (result.success) Moss else Blood,
        )
        val lines = buildList {
            if (result.success) {
                add("+${result.gold} золота и +${result.points} славы")
                if (result.streak > 1) add("Серия: ${result.streak} подряд")
            } else {
                add(if (result.gold == 0) "Серия обнулилась" else "−${-result.gold} золота, серия обнулилась")
            }
            result.find?.let { add("Находка за серию: $it") }
            result.rankUp?.let { add("Новое звание: ${it.title}") }
            result.opened.forEach { add("${it.glyph} Достижение: ${it.title}") }
        }
        lines.forEachIndexed { i, line ->
            Text(
                line,
                style = MaterialTheme.typography.bodyMedium,
                color = if (i == 0) Bone else Gold,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

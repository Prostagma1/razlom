package io.github.prostagma1.razlom.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import io.github.prostagma1.razlom.game.Ability
import io.github.prostagma1.razlom.game.Combatant
import io.github.prostagma1.razlom.game.Dice
import io.github.prostagma1.razlom.game.Hero
import io.github.prostagma1.razlom.game.Status
import io.github.prostagma1.razlom.game.Team
import io.github.prostagma1.razlom.game.UnitType
import io.github.prostagma1.razlom.ui.theme.Arcane
import io.github.prostagma1.razlom.ui.theme.Bone
import io.github.prostagma1.razlom.ui.theme.Ember
import io.github.prostagma1.razlom.ui.theme.Frost
import io.github.prostagma1.razlom.ui.theme.Steel

/** Что показывать в карточке — одинаково для бойца в бою и для героя на карте. */
data class UnitFacts(
    val type: UnitType,
    val hp: Int,
    val maxHp: Int,
    val damage: Dice,
    val friendly: Boolean,
    val shield: Int = 0,
    val cooldown: Int = 0,
    val statuses: List<Pair<Status, Int>> = emptyList(),
)

fun Combatant.facts() = UnitFacts(
    type = type,
    hp = hp,
    maxHp = maxHp,
    damage = damage,
    friendly = team == Team.PLAYER,
    shield = shield,
    cooldown = cooldown,
    statuses = statuses.filterValues { it > 0 }.toList(),
)

fun Hero.facts() = UnitFacts(
    type = type,
    hp = hp,
    maxHp = maxHp,
    damage = damage,
    friendly = true,
)

/** Подробная карточка бойца: всё, что о нём стоит знать перед ходом. */
@Composable
fun UnitCard(facts: UnitFacts, onClose: (() -> Unit)? = null, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(PanelShape)
            .background(MaterialTheme.colorScheme.surface)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Token(facts.type.glyph, facts.friendly, 42.dp)
            Spacer(Modifier.size(10.dp))
            Column(Modifier.weight(1f)) {
                Text(facts.type.name, style = MaterialTheme.typography.titleLarge, color = Bone)
                Text(
                    "${facts.hp}/${facts.maxHp} HP" +
                        if (facts.shield > 0) ", щит ${facts.shield}" else "",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (facts.shield > 0) Frost else Steel,
                )
            }
            if (onClose != null) {
                TextButton(onClick = onClose) { Text("Закрыть", color = Steel) }
            }
        }

        HealthBar(facts.hp, facts.maxHp, Modifier.padding(top = 10.dp, bottom = 12.dp), facts.friendly)

        Row(Modifier.fillMaxWidth()) {
            Figure("${facts.damage.min}–${facts.damage.max}", "урон", Modifier.weight(1f))
            Figure("${facts.type.range}", "дальность", Modifier.weight(1f))
            Figure("${facts.type.move}", "ход", Modifier.weight(1f))
            Figure("${facts.type.vision}", "обзор", Modifier.weight(1f))
            Figure("${facts.type.speed}", "скорость", Modifier.weight(1f))
        }

        Text(
            "Кости: здоровье ${facts.type.hp}, урон ${facts.damage}",
            style = MaterialTheme.typography.labelSmall,
            color = Steel,
            modifier = Modifier.padding(top = 6.dp),
        )

        if (facts.type.ability != Ability.NONE) {
            Spacer(Modifier.height(8.dp))
            Text(
                "Особенность: " + abilityText(facts.type.ability),
                style = MaterialTheme.typography.labelMedium,
                color = Bone,
            )
        }

        facts.type.active?.let { skill ->
            Spacer(Modifier.height(4.dp))
            Text(
                buildString {
                    append(skill.name)
                    append(if (facts.cooldown > 0) " (через ${facts.cooldown} хода)" else " (готова)")
                    append(": ")
                    append(skill.description)
                },
                style = MaterialTheme.typography.labelMedium,
                color = if (facts.cooldown > 0) Steel else Arcane,
            )
        }

        if (facts.statuses.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(
                facts.statuses.joinToString("  ") { (status, turns) ->
                    "${status.glyph} ${status.label}: $turns"
                },
                style = MaterialTheme.typography.labelMedium,
                color = Ember,
            )
        }
    }
}

private fun abilityText(ability: Ability) = when (ability) {
    Ability.HEAL -> "лечит союзника вместо удара"
    Ability.SPLASH -> "задевает всех рядом с целью"
    Ability.FLANK -> "+50% урона, если рядом с целью свой"
    Ability.PIERCE -> "пробивает второго на линии"
    Ability.NONE -> ""
}

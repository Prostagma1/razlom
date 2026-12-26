package io.github.prostagma1.razlom.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import io.github.prostagma1.razlom.game.Hero
import io.github.prostagma1.razlom.ui.theme.Blood
import io.github.prostagma1.razlom.ui.theme.Bone
import io.github.prostagma1.razlom.ui.theme.InkRaised
import io.github.prostagma1.razlom.ui.theme.Steel

/** Отряд целиком, без прокрутки: в нём не больше пяти бойцов. */
@Composable
fun PartyBar(party: List<Hero>, modifier: Modifier = Modifier) {
    // Карточка бойца живёт прямо здесь: полоска отряда есть на всех экранах.
    var card by remember { mutableStateOf<Hero?>(null) }
    card?.let { hero ->
        Dialog(onDismissRequest = { card = null }) {
            UnitCard(hero.facts(), onClose = { card = null })
        }
    }

    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        party.forEach { hero ->
            val wounded = hero.hp <= hero.maxHp * 0.35f
            Column(
                Modifier
                    .weight(1f)
                    .clip(PanelShape)
                    .background(InkRaised)
                    .clickable { card = hero }
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Token(hero.type.glyph, friendly = true, size = 30.dp)
                Text(
                    hero.type.name,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = Steel,
                )
                Text(
                    "${hero.hp}/${hero.maxHp}",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (wounded) Blood else Bone,
                )
                HealthBar(hero.hp, hero.maxHp)
            }
        }
    }
}

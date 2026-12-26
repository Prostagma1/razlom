package io.github.prostagma1.razlom.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.prostagma1.razlom.game.Hero
import io.github.prostagma1.razlom.game.Reward
import io.github.prostagma1.razlom.game.Settlement
import io.github.prostagma1.razlom.ui.theme.Blood
import io.github.prostagma1.razlom.ui.theme.Bone
import io.github.prostagma1.razlom.ui.theme.Ember
import io.github.prostagma1.razlom.ui.theme.Gold
import io.github.prostagma1.razlom.ui.theme.Moss
import io.github.prostagma1.razlom.ui.theme.Steel

@Composable
fun RewardScreen(
    title: String,
    settlement: Settlement?,
    rewards: List<Reward>,
    party: List<Hero>,
    onPick: (Reward) -> Unit,
) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            settlement?.let { SettlementBanner(it, Modifier.padding(bottom = 14.dp)) }
            Text(title, style = MaterialTheme.typography.headlineSmall, color = Bone)
            Text(
                "Возьмите что-то одно",
                style = MaterialTheme.typography.bodyMedium,
                color = Steel,
                modifier = Modifier.padding(bottom = 4.dp),
            )
            rewards.forEach { reward ->
                ChoiceRow(
                    title = reward.title,
                    description = reward.description,
                    onClick = { onPick(reward) },
                    icon = { RewardIcon(reward) },
                )
            }
        }
        Heading("Ваш отряд", Modifier.padding(top = 12.dp, bottom = 8.dp))
        PartyBar(party)
    }
}

@Composable
private fun RewardIcon(reward: Reward) = when (reward) {
    is Reward.Recruit -> Token(reward.type.glyph, friendly = true, size = 40.dp)
    is Reward.Trophy -> Sign("◆", Gold)
    Reward.PartyAttack -> Sign("⚔", Ember)
    Reward.PartyHealth -> Sign("♥", Blood)
    Reward.FullHeal -> Sign("✚", Moss)
}

package io.github.prostagma1.razlom.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.prostagma1.razlom.game.Game
import io.github.prostagma1.razlom.game.ShopOffer
import io.github.prostagma1.razlom.ui.theme.Blood
import io.github.prostagma1.razlom.ui.theme.Bone
import io.github.prostagma1.razlom.ui.theme.Ember
import io.github.prostagma1.razlom.ui.theme.Gold
import io.github.prostagma1.razlom.ui.theme.Moss
import io.github.prostagma1.razlom.ui.theme.Steel

@Composable
fun ShopScreen(game: Game, onBuy: (ShopOffer) -> Unit, onLeave: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Лавка", style = MaterialTheme.typography.headlineSmall, color = Bone)
            GoldTag(game.gold)
        }
        Text(
            if (game.shop.isEmpty()) "Всё раскуплено" else "Нажмите на товар, чтобы купить",
            style = MaterialTheme.typography.bodyMedium,
            color = Steel,
            modifier = Modifier.padding(top = 4.dp, bottom = 14.dp),
        )

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            game.shop.forEach { offer ->
                val affordable = game.canAfford(offer)
                ChoiceRow(
                    title = offer.title,
                    description = offer.description,
                    onClick = { onBuy(offer) },
                    enabled = affordable,
                    icon = { OfferIcon(offer) },
                ) {
                    Column(horizontalAlignment = Alignment.End) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Coin(12.dp)
                            Text(
                                "${offer.price}",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (affordable) Gold else Steel,
                            )
                        }
                        if (!affordable && offer.price > game.gold) {
                            Text(
                                "ещё ${offer.price - game.gold}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Blood,
                            )
                        }
                    }
                }
            }
        }

        RelicChips(game.relics, Modifier.padding(top = 10.dp))
        PartyBar(game.party, Modifier.padding(vertical = 12.dp))
        MainButton("Идти дальше", Modifier.fillMaxWidth(), onClick = onLeave)
    }
}

@Composable
private fun OfferIcon(offer: ShopOffer) = when (offer) {
    is ShopOffer.Hire -> Token(offer.type.glyph, friendly = true, size = 40.dp)
    is ShopOffer.Trinket -> Sign("◆", Gold)
    ShopOffer.Mend -> Sign("✚", Moss)
    ShopOffer.Whetstone -> Sign("⚔", Ember)
}

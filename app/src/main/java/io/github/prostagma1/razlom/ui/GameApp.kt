package io.github.prostagma1.razlom.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.github.prostagma1.razlom.game.Game
import io.github.prostagma1.razlom.game.NodeKind
import io.github.prostagma1.razlom.game.Screen
import io.github.prostagma1.razlom.ui.screens.BattleScreen
import io.github.prostagma1.razlom.ui.screens.Confirm
import io.github.prostagma1.razlom.ui.screens.ContractScreen
import io.github.prostagma1.razlom.ui.screens.EndScreen
import io.github.prostagma1.razlom.ui.screens.MapScreen
import io.github.prostagma1.razlom.ui.screens.MenuScreen
import io.github.prostagma1.razlom.ui.screens.RewardScreen
import io.github.prostagma1.razlom.ui.screens.ShopScreen

@Composable
fun GameApp(game: Game) {
    val sounds = remember(game) { SoundPlayer { game.profile.soundOn } }
    DisposableEffect(sounds) { onDispose { sounds.release() } }
    CompositionLocalProvider(LocalSounds provides sounds) { GameScreens(game) }
}

@Composable
private fun GameScreens(game: Game) {
    var askExit by remember { mutableStateOf(false) }

    // Системная «назад» больше не закрывает игру посреди боя.
    BackHandler(enabled = game.screen != Screen.MENU) {
        when (game.screen) {
            Screen.GAME_OVER, Screen.RUN_WON -> game.toMenu()
            else -> askExit = true
        }
    }

    if (askExit) {
        Confirm(
            title = "Выйти в меню?",
            text = "Забег сохранится. Вернуться к нему можно кнопкой «Продолжить забег».",
            yes = "Выйти",
            no = "Остаться",
            onYes = {
                askExit = false
                game.exitToMenu()
            },
            onNo = { askExit = false },
        )
    }

    Scaffold(modifier = Modifier.fillMaxSize()) { padding ->
        AnimatedContent(
            targetState = game.screen,
            modifier = Modifier.padding(padding),
            transitionSpec = {
                (fadeIn(tween(320)) + scaleIn(tween(320), initialScale = 0.96f)) togetherWith
                    fadeOut(tween(180))
            },
            label = "screen",
        ) { screen ->
            Box(Modifier.fillMaxSize()) {
                when (screen) {
                    Screen.MENU -> MenuScreen(
                        game = game,
                        onContinue = { game.continueRun() },
                        onStart = { game.newRun(it) },
                    )

                    Screen.MAP -> MapScreen(
                        game = game,
                        onEnter = game::enterNode,
                        onMenu = { askExit = true },
                    )

                    Screen.CONTRACT -> game.battle?.let { ContractScreen(game, it) }

                    Screen.BATTLE -> game.battle?.let {
                        BattleScreen(it, game.contract, last = game.currentKind == NodeKind.BOSS, onFinished = game::resolveBattle)
                    }

                    Screen.REWARD -> RewardScreen(
                        title = when (game.currentKind) {
                            NodeKind.RECRUIT -> "Наёмники у костра"
                            NodeKind.ELITE -> "Богатая добыча"
                            else -> "Трофеи"
                        },
                        settlement = game.settlement,
                        rewards = game.rewards,
                        party = game.party,
                        onPick = game::takeReward,
                    )

                    Screen.SHOP -> ShopScreen(
                        game = game,
                        onBuy = game::buy,
                        onLeave = game::leaveShop,
                    )

                    Screen.GAME_OVER -> EndScreen(
                        title = "Отряд не вернулся",
                        subtitle = "Разлом сомкнулся за вами. Следующие пойдут дальше.",
                        game = game,
                        onRestart = { game.newRun(game.lastSquad) },
                        onMenu = game::toMenu,
                    )

                    Screen.RUN_WON -> EndScreen(
                        title = "Пожиратель повержен",
                        subtitle = "Отряд прошёл все восемь переходов. Попробуйте другой состав.",
                        game = game,
                        onRestart = { game.newRun(game.lastSquad) },
                        onMenu = game::toMenu,
                    )
                }
            }
        }
    }
}

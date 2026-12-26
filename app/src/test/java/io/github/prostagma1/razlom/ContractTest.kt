package io.github.prostagma1.razlom

import io.github.prostagma1.razlom.game.Achievement
import io.github.prostagma1.razlom.game.BattleState
import io.github.prostagma1.razlom.game.Contract
import io.github.prostagma1.razlom.game.ContractStats
import io.github.prostagma1.razlom.game.Game
import io.github.prostagma1.razlom.game.Goal
import io.github.prostagma1.razlom.game.MemoryStorage
import io.github.prostagma1.razlom.game.Outcome
import io.github.prostagma1.razlom.game.Rank
import io.github.prostagma1.razlom.game.Screen
import io.github.prostagma1.razlom.game.Storage
import io.github.prostagma1.razlom.game.Team
import io.github.prostagma1.razlom.game.Tier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ContractTest {

    private fun atOffers(storage: Storage = MemoryStorage()): Game =
        Game(Random(7), storage).apply {
            newRun()
            enterNode(available.first())
        }

    private fun BattleState.side(team: Team) = units.filter { it.team == team }

    /** Кладёт всю сторону разом и даёт бою заметить исход. */
    private fun BattleState.fell(team: Team) {
        side(team).forEach { it.hp = 0 }
        endTurn()
    }

    /** Условие, которое в выигранном бою выполнено или сорвано наверняка. */
    private fun deal(met: Boolean, tier: Tier = Tier.BOLD) =
        Contract(tier, listOf(Goal.Rounds(if (met) 99 else 0)), bonus = 40, penalty = 15)

    @Test
    fun `перед боем предлагают по контракту каждой ступени`() {
        val game = atOffers()

        assertEquals(Screen.CONTRACT, game.screen)
        assertEquals(Tier.entries.toList(), game.offers.map { it.tier })
        assertTrue(game.offers.zipWithNext().all { (a, b) -> a.bonus < b.bonus && a.penalty < b.penalty })

        val choice = game.offers[1]
        game.signContract(choice)
        assertEquals(Screen.BATTLE, game.screen)
        assertEquals(choice, game.contract)
        assertTrue(game.offers.isEmpty())
    }

    @Test
    fun `выполненный контракт добавляет золото и славу`() {
        val game = atOffers()
        game.signContract(deal(met = true))
        game.battle!!.fell(Team.ENEMY)
        assertEquals(Outcome.VICTORY, game.battle!!.outcome)
        game.resolveBattle()

        val result = game.settlement!!
        assertTrue(result.success)
        assertEquals(40, result.gold)
        assertEquals(Tier.BOLD.points, game.profile.contracts.points)
        assertEquals(1, game.runContracts.streak)
        assertTrue(Achievement.FIRST_DEAL in game.profile.achievements)
        assertNull("контракт действует один бой", game.contract)
    }

    @Test
    fun `сорванный контракт удерживает золото и обнуляет серию`() {
        val plain = atOffers().apply {
            signContract(null)
            battle!!.fell(Team.ENEMY)
            resolveBattle()
        }
        assertNull(plain.settlement)

        val game = atOffers()
        game.runContracts = ContractStats(streak = 2, bestStreak = 2)
        game.signContract(deal(met = false))
        game.battle!!.fell(Team.ENEMY)
        game.resolveBattle()

        assertFalse(game.settlement!!.success)
        assertEquals(plain.gold - 15, game.gold)
        assertEquals(0, game.runContracts.streak)
        assertEquals(2, game.runContracts.bestStreak)
        assertEquals(0, game.profile.contracts.points)
    }

    @Test
    fun `поражение срывает любой контракт`() {
        val game = atOffers()
        game.signContract(deal(met = true))
        game.battle!!.fell(Team.PLAYER)
        game.resolveBattle()

        assertEquals(Screen.GAME_OVER, game.screen)
        assertFalse(game.settlement!!.success)
        assertEquals(0, game.runContracts.totalDone)
        assertEquals(1, game.runContracts.totalTaken)
    }

    @Test
    fun `условия следят за потерями павшими и первым убитым`() {
        val battle = atOffers().battle!!
        val party = battle.side(Team.PLAYER)
        val foes = battle.side(Team.ENEMY)
        val losses = Goal.Losses(limit = 5, startHp = party.sumOf { it.hp })

        party.first().hp -= 6
        assertFalse("потери ещё можно отлечить", losses.broken(battle))
        assertFalse(Goal.NoFallen.broken(battle))
        party.last().hp = 0
        assertTrue(Goal.NoFallen.broken(battle))
        assertFalse("никого ещё не убили", Goal.Hunt(foes.first().id, "враг").broken(battle))

        battle.fell(Team.ENEMY)
        assertTrue(losses.broken(battle))
    }

    @Test
    fun `контракт и предложения переживают перезапуск`() {
        val storage = MemoryStorage()
        val game = atOffers(storage)
        val offers = game.offers

        val atChoice = Game(Random(1), storage)
        assertTrue(atChoice.continueRun())
        assertEquals(Screen.CONTRACT, atChoice.screen)
        assertEquals(offers, atChoice.offers)

        atChoice.signContract(atChoice.offers.last())
        val inBattle = Game(Random(2), storage)
        assertTrue(inBattle.continueRun())
        assertEquals(Screen.BATTLE, inBattle.screen)
        assertEquals(offers.last(), inBattle.contract)
    }

    @Test
    fun `запись контракта читается обратно`() {
        val contract = Contract(
            Tier.DARING,
            listOf(Goal.Rounds(4), Goal.Losses(12, 90), Goal.Hunt(5, "Вожак"), Goal.NoFallen),
            bonus = 60, penalty = 30,
        )
        assertEquals(contract, Contract.decode(contract.encode()))
        assertNull(Contract.decode("мусор"))

        val stats = ContractStats().with(Tier.BOLD, true, 20).with(Tier.DARING, false, -30)
        assertEquals(stats, ContractStats.decode(stats.encode()))
        assertNotNull(stats.advice)
    }

    @Test
    fun `звание растёт со славой`() {
        assertEquals(Rank.NOVICE, Rank.of(99))
        assertEquals(Rank.HIRED, Rank.of(100))
        assertEquals(0.5f, Rank.HIRED.progress(200), 0.001f)
        assertEquals(1f, Rank.LEGEND.progress(5000), 0.001f)
    }
}

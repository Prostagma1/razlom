package io.github.prostagma1.razlom

import io.github.prostagma1.razlom.game.Achievement
import io.github.prostagma1.razlom.game.Game
import io.github.prostagma1.razlom.game.Intuition
import io.github.prostagma1.razlom.game.MemoryStorage
import io.github.prostagma1.razlom.game.Rank
import io.github.prostagma1.razlom.game.RiskBand
import io.github.prostagma1.razlom.game.RiskStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class IntuitionTest {

    @Test
    fun `границы ступеней`() {
        assertEquals(RiskBand.RARE, RiskBand.of(0.249))
        assertEquals(RiskBand.UNLIKELY, RiskBand.of(0.25))
        assertEquals(RiskBand.LIKELY, RiskBand.of(0.5))
        assertEquals(RiskBand.SURE, RiskBand.of(0.75))
    }

    @Test
    fun `очки растут с серией, а промах её рвёт`() {
        var s = RiskStats()
        s = Intuition.score(s, 0.6, RiskBand.LIKELY, 8.0)
        assertEquals(10, s.points)
        s = Intuition.score(s, 0.6, RiskBand.LIKELY, 2.0)
        assertEquals(10 + 12 + 5, s.points)
        s = Intuition.score(s, 0.6, RiskBand.SURE, 2.0)
        assertEquals(30, s.points)
        assertEquals(0, s.streak)
        assertEquals(2, s.bestStreak)
        assertEquals(1, s.bias)
        s = Intuition.score(s, 0.6, null, 12.0)
        assertEquals(30, s.points)
        assertEquals(4, s.asked)
    }

    @Test
    fun `прогнозы и достижения переживают перезапуск`() {
        val storage = MemoryStorage()
        val game = Game(Random(3), storage).apply { newRun() }
        val p = game.predict(0.9, RiskBand.SURE, 1.0)
        assertEquals(listOf(Achievement.FIRST, Achievement.COOL), p.opened)
        assertNull(p.find)
        game.predict(0.9, RiskBand.SURE, 1.0)
        assertNotNull("третий подряд даёт находку", game.predict(0.9, RiskBand.SURE, 1.0).find)
        game.toggleSound()

        val again = Game(Random(3), storage)
        assertEquals(game.profile.risk, again.profile.risk)
        assertEquals(game.profile.achievements, again.profile.achievements)
        assertEquals(false, again.profile.soundOn)
        assertTrue(again.continueRun())
        assertEquals(game.runRisk, again.runRisk)
        assertEquals(game.runAchievements, again.runAchievements)
    }

    @Test
    fun `звания идут по порогам`() {
        assertEquals(Rank.NOVICE, Rank.of(99))
        assertEquals(Rank.COUNTER, Rank.of(100))
        assertEquals(0.5f, Rank.COUNTER.progress(200), 0.001f)
        assertEquals(Rank.SEER, Rank.of(9999))
    }
}

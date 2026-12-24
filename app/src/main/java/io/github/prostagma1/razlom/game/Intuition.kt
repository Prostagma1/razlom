package io.github.prostagma1.razlom.game

import kotlin.math.abs
import kotlin.random.Random

/**
 * Прогнозы риска — прикладная часть игры. Перед ударом с неясным исходом игрок
 * сам оценивает шанс убить цель, а игра сверяет оценку с точным распределением
 * костей. Очки дают за точность оценки, а не за удачу броска: верный прогноз
 * остаётся верным, даже если кость легла против него.
 */
enum class RiskBand(val label: String, val range: String) {
    RARE("Вряд ли", "до 25%"),
    UNLIKELY("Скорее нет", "25–50%"),
    LIKELY("Скорее да", "50–75%"),
    SURE("Наверняка", "от 75%");

    companion object {
        fun of(chance: Double): RiskBand = when {
            chance < 0.25 -> RARE
            chance < 0.50 -> UNLIKELY
            chance < 0.75 -> LIKELY
            else -> SURE
        }
    }
}

/** Счёт прогнозов: один за забег, второй за всё время. */
data class RiskStats(
    val asked: Int = 0,
    val exact: Int = 0,
    val points: Int = 0,
    val streak: Int = 0,
    val bestStreak: Int = 0,
    /** Сумма отклонений в ступенях: плюс — игрок завышает шансы, минус — занижает. */
    val bias: Int = 0,
) {
    val accuracy: Int get() = if (asked == 0) 0 else exact * 100 / asked

    /** Вывод о привычке игрока — то, ради чего всё считается. */
    val advice: String
        get() = when {
            asked == 0 -> "Прогнозов не было. Оценивайте шанс перед ударом — игра покажет, где вы ошибаетесь."
            asked < 3 -> "Прогнозов пока мало, чтобы судить о привычке."
            bias * 3 >= asked -> "Вы чаще завышаете шансы. Перед риском спросите себя: сколько исходов против меня?"
            bias * 3 <= -asked -> "Вы чаще занижаете шансы. Осторожность тоже стоит ходов — считайте исходы в свою пользу."
            accuracy >= 70 -> "Вы оцениваете риск трезво: без лишнего оптимизма и страха."
            else -> "Явного перекоса нет, но оценки неточны. Считайте, сколько бросков из всех вас устроит."
        }

    fun encode() = listOf(asked, exact, points, streak, bestStreak, bias).joinToString("|")

    companion object {
        fun decode(text: String?): RiskStats {
            val f = text?.split('|')?.mapNotNull { it.toIntOrNull() } ?: return RiskStats()
            if (f.size != 6) return RiskStats()
            return RiskStats(f[0], f[1], f[2], f[3], f[4], f[5])
        }
    }
}

/** Звание за очки прогнозов, накопленные во всех забегах. */
enum class Rank(val title: String, val from: Int) {
    NOVICE("Новичок", 0),
    COUNTER("Счетовод", 100),
    SCOUT("Разведчик риска", 300),
    STRATEGIST("Стратег", 700),
    SEER("Провидец", 1500);

    val next: Rank? get() = entries.getOrNull(ordinal + 1)

    /** Доля пути до следующего звания, от 0 до 1. */
    fun progress(points: Int): Float {
        val goal = next ?: return 1f
        return ((points - from).toFloat() / (goal.from - from)).coerceIn(0f, 1f)
    }

    companion object {
        fun of(points: Int): Rank = entries.last { points >= it.from }
    }
}

enum class Achievement(val glyph: String, val title: String, val hint: String) {
    FIRST("🎯", "Первый расчёт", "Сделать точный прогноз"),
    STREAK("🔥", "Пять в ряд", "Пять точных прогнозов подряд"),
    COOL("⚡", "Холодная голова", "Точный прогноз быстрее трёх секунд"),
    EYE("👁", "Глазомер", "Двадцать точных прогнозов за всё время"),
    SOBER("⚖", "Трезвый взгляд", "Закончить забег с точностью от 70% при десяти прогнозах"),
    DEPTH("🗺", "За половину", "Дойти до пятого перехода"),
    DEVOURER("👑", "Пожиратель повержен", "Пройти забег до конца");
}

/** Случайная находка за каждые три точных прогноза подряд. */
sealed interface Find {
    val text: String

    data class Coins(val amount: Int) : Find {
        override val text get() = "+$amount золота"
    }

    data class Ward(val amount: Int) : Find {
        override val text get() = "щит +$amount бойцу"
    }
}

/** Чем закончился один прогноз. [guess] пуст, если время вышло. */
data class Prediction(
    val chance: Double,
    val guess: RiskBand?,
    val points: Int,
    val streak: Int,
    val fast: Boolean,
    val find: Find?,
    val opened: List<Achievement>,
    val rankUp: Rank?,
) {
    val actual: RiskBand get() = RiskBand.of(chance)
    val exact: Boolean get() = guess == actual
}

object Intuition {
    const val TIME_LIMIT = 12.0
    const val PER_BATTLE = 4
    private const val FAST = 5.0
    private const val FIND_EVERY = 3

    /** Спрашивать есть смысл, только если исход неясен: почти очевидное лишь тратит лимит. */
    fun worthAsking(forecast: BattleState.Forecast): Boolean =
        !forecast.healing && forecast.lethalChance in 0.08..0.97

    /** Новый счёт после прогноза. Соседняя ступень даёт утешительные очки, но рвёт серию. */
    fun score(before: RiskStats, chance: Double, guess: RiskBand?, seconds: Double): RiskStats {
        val actual = RiskBand.of(chance)
        val off = guess?.let { it.ordinal - actual.ordinal }
        val streak = if (off == 0) before.streak + 1 else 0
        val gained = when {
            off == 0 -> 10 + minOf(streak - 1, 5) * 2 + if (seconds <= FAST) 5 else 0
            off != null && abs(off) == 1 -> 3
            else -> 0
        }
        return before.copy(
            asked = before.asked + 1,
            exact = before.exact + if (off == 0) 1 else 0,
            points = before.points + gained,
            streak = streak,
            bestStreak = maxOf(before.bestStreak, streak),
            bias = before.bias + (off ?: 0),
        )
    }

    fun isFast(seconds: Double) = seconds <= FAST

    fun find(streak: Int, rng: Random): Find? = when {
        streak == 0 || streak % FIND_EVERY != 0 -> null
        rng.nextBoolean() -> Find.Coins(rng.nextInt(8, 16))
        else -> Find.Ward(5)
    }
}

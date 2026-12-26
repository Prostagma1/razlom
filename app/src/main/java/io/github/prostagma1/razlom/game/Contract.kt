package io.github.prostagma1.razlom.game

import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Контракты — прикладная часть игры. Перед боем игрок видит врагов и свой отряд
 * и сам решает, какую цель потянет. Чем труднее цель, тем больше награда и тем
 * дороже срыв. Так тренируется умение соизмерять риск со своими силами.
 */
enum class Tier(
    val title: String,
    val points: Int,
    /** Доли от обычного заработка за бой: сколько добавят и сколько удержат. */
    val bonusPercent: Int,
    val penaltyPercent: Int,
) {
    CAUTIOUS("Осторожный", 10, 30, 20),
    BOLD("Смелый", 25, 80, 50),
    DARING("Дерзкий", 60, 200, 100),
}

/** Одно условие контракта. Проверяется прямо по состоянию боя. */
sealed interface Goal {
    val text: String

    /** Короткая запись с ходом выполнения — для строки над полем. */
    fun progress(battle: BattleState): String

    /** Условие уже не выполнить, чем бы бой ни кончился. */
    fun broken(battle: BattleState): Boolean

    /** Выполнено ли условие к победе. */
    fun met(battle: BattleState): Boolean = !broken(battle)

    data class Rounds(val limit: Int) : Goal {
        override val text get() = "Победить не позже $limit-го раунда"
        override fun progress(battle: BattleState) = "раунд ${battle.round} из $limit"
        override fun broken(battle: BattleState) = battle.round > limit
    }

    /** Потери считаются от здоровья отряда на входе в бой, лечение их возвращает. */
    data class Losses(val limit: Int, val startHp: Int) : Goal {
        private fun lost(battle: BattleState) =
            (startHp - battle.units.filter { it.team == Team.PLAYER }.sumOf { it.hp }).coerceAtLeast(0)

        override val text get() = "Потерять за бой не больше $limit HP"
        override fun progress(battle: BattleState) = "потери ${lost(battle)} из $limit HP"

        // Потери можно отлечить, поэтому до конца боя контракт не сорван.
        override fun broken(battle: BattleState) = battle.outcome != null && lost(battle) > limit
    }

    data object NoFallen : Goal {
        override val text = "Никто из отряда не должен пасть"
        override fun progress(battle: BattleState) = "никто не пал"
        override fun broken(battle: BattleState) =
            battle.units.any { it.team == Team.PLAYER && !it.alive }
    }

    /** Помеченный враг должен пасть раньше остальных. */
    data class Hunt(val unitId: Int, val name: String) : Goal {
        override val text get() = "Первым убить врага с меткой ★ ($name)"
        override fun progress(battle: BattleState) =
            if (battle.firstFoeDown == unitId) "★ повержен первым" else "первым — ★ $name"

        override fun broken(battle: BattleState) =
            battle.firstFoeDown.let { it != null && it != unitId }
    }
}

data class Contract(
    val tier: Tier,
    val goals: List<Goal>,
    /** Золото сверх обычного за выполнение и вычет за срыв. */
    val bonus: Int,
    val penalty: Int,
) {
    fun broken(battle: BattleState): Boolean =
        battle.outcome == Outcome.DEFEAT || goals.any { it.broken(battle) }

    fun fulfilled(battle: BattleState): Boolean =
        battle.outcome == Outcome.VICTORY && goals.all { it.met(battle) }

    fun encode(): String = listOf(
        tier.name, bonus, penalty,
        goals.joinToString(";") {
            when (it) {
                is Goal.Rounds -> "ROUNDS,${it.limit}"
                is Goal.Losses -> "LOSSES,${it.limit},${it.startHp}"
                is Goal.Hunt -> "HUNT,${it.unitId},${it.name}"
                Goal.NoFallen -> "NOFALLEN"
            }
        },
    ).joinToString("|")

    companion object {
        fun decode(raw: String): Contract? = runCatching {
            val f = raw.split('|')
            val goals = f[3].split(';').map { part ->
                val g = part.split(',')
                when (g[0]) {
                    "ROUNDS" -> Goal.Rounds(g[1].toInt())
                    "LOSSES" -> Goal.Losses(g[1].toInt(), g[2].toInt())
                    "HUNT" -> Goal.Hunt(g[1].toInt(), g[2])
                    "NOFALLEN" -> Goal.NoFallen
                    else -> error("неизвестное условие ${g[0]}")
                }
            }
            Contract(Tier.valueOf(f[0]), goals, f[1].toInt(), f[2].toInt())
        }.getOrNull()
    }
}

object Contracts {
    /**
     * По одному контракту каждой ступени. Пороги считаются от нынешних отряда и
     * врагов, а множители подобраны по автобоям: осторожный выполняется примерно
     * в девяти боях из десяти, смелый — в двух из трёх, дерзкий — в двух из пяти.
     */
    fun offers(battle: BattleState, kind: NodeKind, row: Int, earned: Int, rng: Random): List<Contract> {
        val party = battle.units.filter { it.team == Team.PLAYER }
        val foes = battle.units.filter { it.team == Team.ENEMY }

        // За сколько раундов отряд обычно управляется: запас здоровья врагов
        // на средний урон, плюс время на сближение.
        val damage = party.filter { it.type.ability != Ability.HEAL }
            .sumOf { it.damage.nominal }.coerceAtLeast(1)
        val usual = (foes.sumOf { it.hp }.toDouble() / damage + 1.9).roundToInt().coerceIn(3, 12)

        val startHp = party.sumOf { it.hp }
        val usualLoss = 0.05 + 0.015 * row + if (kind == NodeKind.BOSS) 0.06 else 0.02
        fun losses(factor: Double) = Goal.Losses(
            (party.sumOf { it.maxHp } * usualLoss * factor).roundToInt().coerceAtLeast(3), startHp,
        )

        val prey = foes.maxBy { it.hp }
        val hunt = Goal.Hunt(prey.id, prey.type.name)
        val early = row <= 1

        val cautious = buildList {
            add(listOf(Goal.Rounds(usual + 1)))
            add(listOf(losses(2.4)))
            if (early) add(listOf(Goal.NoFallen))
        }
        val bold = buildList {
            add(listOf(Goal.Rounds(usual)))
            add(listOf(losses(1.0)))
            // Сама по себе охота удаётся почти всегда, поэтому к ней идёт запас потерь.
            add(listOf(hunt, losses(2.0)))
            if (!early) add(listOf(Goal.NoFallen))
        }
        val daring = listOf(
            listOf(Goal.Rounds(usual - 1)),
            listOf(Goal.Rounds(usual), losses(1.0)),
            listOf(hunt, Goal.Rounds(usual)),
            listOf(hunt, losses(1.0)),
        )
        return listOf(Tier.CAUTIOUS to cautious, Tier.BOLD to bold, Tier.DARING to daring)
            .map { (tier, pool) ->
                Contract(
                    tier, pool.random(rng),
                    bonus = earned * tier.bonusPercent / 100,
                    penalty = earned * tier.penaltyPercent / 100,
                )
            }
    }
}

/** Итоги по контрактам: один счёт за забег, второй за всё время. */
data class ContractStats(
    val points: Int = 0,
    val streak: Int = 0,
    val bestStreak: Int = 0,
    /** Чистый доход от контрактов в золоте, может быть и отрицательным. */
    val gold: Int = 0,
    /** Взято и выполнено по ступеням, в порядке [Tier]. */
    val taken: List<Int> = List(3) { 0 },
    val done: List<Int> = List(3) { 0 },
) {
    val totalTaken: Int get() = taken.sum()
    val totalDone: Int get() = done.sum()

    fun with(tier: Tier, success: Boolean, goldChange: Int): ContractStats {
        val run = if (success) streak + 1 else 0
        return copy(
            points = points + if (success) tier.points + minOf(run - 1, 4) * 5 else 0,
            streak = run,
            bestStreak = maxOf(bestStreak, run),
            gold = gold + goldChange,
            taken = taken.bump(tier),
            done = if (success) done.bump(tier) else done,
        )
    }

    /** Вывод о том, как игрок соизмеряет цели с силами. */
    val advice: String
        get() = when {
            totalTaken == 0 -> "Контрактов не было. Отказ — тоже решение, но без риска нет и прибавки."
            totalTaken < 3 -> "Контрактов пока мало, чтобы судить о привычке."
            totalDone * 2 < totalTaken ->
                "Вы берёте больше, чем тянет отряд. Сначала сравните силы, потом выбирайте награду."
            totalDone == totalTaken && taken[0] * 2 > totalTaken ->
                "Вы осторожничаете: все цели взяты с запасом. Можно рискнуть на ступень выше."
            totalDone * 10 >= totalTaken * 7 -> "Вы верно соизмеряете риск со своими силами."
            else -> "Срывается заметная часть целей. С раненым отрядом берите цель полегче или идите без контракта."
        }

    fun encode() = (listOf(points, streak, bestStreak, gold) + taken + done).joinToString("|")

    private fun List<Int>.bump(tier: Tier) = mapIndexed { i, n -> if (i == tier.ordinal) n + 1 else n }

    companion object {
        fun decode(text: String?): ContractStats? {
            val f = text?.split('|')?.mapNotNull { it.toIntOrNull() } ?: return null
            if (f.size != 10) return null
            return ContractStats(f[0], f[1], f[2], f[3], f.subList(4, 7), f.subList(7, 10))
        }
    }
}

/** Звание за славу, накопленную во всех забегах. */
enum class Rank(val title: String, val from: Int) {
    NOVICE("Новичок", 0),
    HIRED("Наёмник", 100),
    SEASONED("Бывалый", 300),
    STRATEGIST("Стратег", 700),
    LEGEND("Легенда", 1500);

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
    FIRST_DEAL("📜", "Слово сдержано", "Выполнить первый контракт"),
    DEAL_STREAK("🔥", "Три подряд", "Выполнить три контракта подряд"),
    DARE("⚡", "Дерзость окупилась", "Выполнить дерзкий контракт"),
    VETERAN("🎖", "Ветеран", "Выполнить пятнадцать контрактов за всё время"),
    MEASURE("🎯", "Точный расчёт", "За забег взять от четырёх контрактов и не сорвать ни одного"),
    DEPTH("🗺", "За половину", "Дойти до пятого перехода"),
    DEVOURER("👑", "Пожиратель повержен", "Пройти забег до конца"),
}

/** Чем закончился контракт — показывается над трофеями. */
data class Settlement(
    val contract: Contract,
    val success: Boolean,
    val gold: Int,
    val points: Int,
    val streak: Int,
    /** Случайная находка за каждый второй контракт подряд. */
    val find: String?,
    val opened: List<Achievement>,
    val rankUp: Rank?,
)

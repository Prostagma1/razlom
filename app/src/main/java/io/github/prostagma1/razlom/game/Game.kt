package io.github.prostagma1.razlom.game

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.random.Random

enum class Screen { MENU, MAP, BATTLE, REWARD, SHOP, GAME_OVER, RUN_WON }

/**
 * Состояние забега: отряд, карта узлов, текущий бой и экран.
 * Один экземпляр живёт на всё приложение.
 */
class Game(
    private val rng: Random = Random.Default,
    private val storage: Storage? = null,
) {
    var screen by mutableStateOf(Screen.MENU)
        internal set

    val party = mutableStateListOf<Hero>()
    val relics = mutableStateListOf<Relic>()

    var gold by mutableIntStateOf(0)
        internal set

    var map by mutableStateOf(MapGenerator.generate(rng))
        internal set

    var battle by mutableStateOf<BattleState?>(null)
        internal set

    var rewards by mutableStateOf<List<Reward>>(emptyList())
        internal set

    var shop by mutableStateOf<List<ShopOffer>>(emptyList())
        internal set

    /** Последнее событие для строчки-подсказки на карте. */
    var notice by mutableStateOf("")
        internal set

    /** Что открылось по итогам забега — показывается на экране финала. */
    var unlocked by mutableStateOf<List<String>>(emptyList())
        internal set

    /** Прогнозы риска этого забега и достижения, взятые за него, — для экрана итогов. */
    var runRisk by mutableStateOf(RiskStats())
        internal set
    var runAchievements by mutableStateOf<List<Achievement>>(emptyList())
        internal set

    val visited = mutableStateListOf<Int>()
    val available = mutableStateListOf<Int>()

    val profile = Profile()

    internal var currentNodeId: Int? = null
    internal var nextHeroUid = 0

    /** Состав, которым играли в прошлый раз — для кнопки «ещё раз». */
    var lastSquad by mutableStateOf(Squads.ZASTAVA)
        private set

    /** Есть ли забег, к которому можно вернуться. */
    var hasSavedRun by mutableStateOf(false)
        private set

    val currentRow: Int get() = currentNodeId?.let { map.nodes[it]?.row } ?: 0
    val currentKind: NodeKind? get() = currentNodeId?.let { map.nodes[it]?.kind }
    val relicSet: Set<Relic> get() = relics.toSet()

    init {
        storage?.read(Storage.PROFILE)?.let { SaveCodec.decodeProfile(it, profile) }
        hasSavedRun = storage?.read(Storage.RUN) != null
    }

    // ---- жизненный цикл забега -----------------------------------------

    fun newRun(squad: Squad = Squads.ZASTAVA) {
        lastSquad = squad
        party.clear()
        relics.clear()
        squad.members.forEach { party += hire(it) }
        gold = 0
        runRisk = RiskStats()
        runAchievements = emptyList()
        map = MapGenerator.generate(rng)
        visited.clear()
        available.clear()
        available += map.rows.first().map { it.id }
        currentNodeId = null
        battle = null
        rewards = emptyList()
        shop = emptyList()
        unlocked = emptyList()
        notice = "Отряд «${squad.name}» выступает в путь · HP " +
            party.joinToString(" / ") { "${it.maxHp}" }
        profile.startRun()
        screen = Screen.MAP
        saveProfile()
        save()
    }

    /** Возвращает игрока в прерванный забег. */
    fun continueRun(): Boolean {
        val text = storage?.read(Storage.RUN) ?: return false
        val ok = SaveCodec.decodeRun(text, this)
        battle?.let { watch(it) }
        if (!ok) {
            storage.delete(Storage.RUN)
            hasSavedRun = false
        }
        return ok
    }

    fun toMenu() {
        screen = Screen.MENU
    }

    /** Выйти в меню посреди забега: состояние остаётся на диске. */
    fun exitToMenu() {
        save()
        screen = Screen.MENU
    }

    fun enterNode(nodeId: Int) {
        val node = map.nodes[nodeId] ?: return
        if (nodeId !in available) return

        currentNodeId = nodeId
        visited += nodeId
        available.clear()

        when (node.kind) {
            NodeKind.REST -> {
                party.forEach { it.heal(maxOf(1, it.maxHp * 3 / 5)) }
                notice = "Привал: отряд перевязал раны"
                openNextChoices(node)
            }

            NodeKind.RECRUIT -> {
                rewards = Encounters.recruitOffer(profile.unlockedUnits, rng)
                screen = Screen.REWARD
            }

            NodeKind.SHOP -> {
                shop = Encounters.shopOffers(party.size, profile.unlockedUnits, relicSet, rng)
                screen = Screen.SHOP
            }

            else -> {
                battle = BattleFactory.create(
                    party,
                    Encounters.foesFor(node.kind, node.row, rng),
                    rng,
                    relicSet,
                ).also { watch(it) }
                screen = Screen.BATTLE
            }
        }
        save()
    }

    /** Вызывается, когда игрок подтвердил исход боя. */
    fun resolveBattle() {
        val state = battle ?: return
        val node = currentNodeId?.let { map.nodes[it] }

        if (state.outcome == Outcome.DEFEAT) {
            unlocked = profile.finishRun(currentRow, won = false)
            awardForRun(currentRow, won = false)
            screen = Screen.GAME_OVER
            saveProfile()
            clearSave()
            return
        }

        // Переносим здоровье обратно в отряд; павшие поднимаются еле живыми.
        party.forEach { hero ->
            val fighter = state.units.firstOrNull { it.heroUid == hero.uid }
            hero.hp = when {
                fighter == null -> hero.hp
                fighter.hp > 0 -> fighter.hp
                else -> maxOf(1, hero.maxHp / 4)
            }
        }
        if (Relic.BANDAGES in relicSet) party.forEach { it.heal(6) }

        val earned = Encounters.goldFor(node?.kind ?: NodeKind.BATTLE, node?.row ?: 0, relicSet)
        gold += earned
        notice = "Золота получено: $earned"

        if (node?.kind == NodeKind.BOSS) {
            unlocked = profile.finishRun(MapGenerator.DEPTH - 1, won = true)
            awardForRun(MapGenerator.DEPTH - 1, won = true)
            screen = Screen.RUN_WON
            saveProfile()
            clearSave()
            return
        }
        rewards = Encounters.rewards(
            partySize = party.size,
            unlocked = profile.unlockedUnits,
            owned = relicSet,
            rng = rng,
            generous = node?.kind == NodeKind.ELITE,
        )
        screen = Screen.REWARD
        save()
    }

    fun takeReward(reward: Reward) {
        var rolled: String? = null
        when (reward) {
            is Reward.Recruit -> if (party.size < Encounters.MAX_PARTY) {
                val hero = hire(reward.type)
                party += hero
                rolled = rolledNotice(hero)
            }

            is Reward.Trophy -> if (reward.relic !in relics) relics += reward.relic

            Reward.PartyAttack -> party.forEach { it.bonusAtk += 2 }
            Reward.PartyHealth -> party.forEach {
                it.bonusHp += 6
                it.heal(6)
            }

            Reward.FullHeal -> party.forEach { it.heal(it.maxHp) }
        }
        notice = rolled ?: reward.title
        rewards = emptyList()
        openNextChoices(currentNodeId?.let { map.nodes[it] })
    }

    // ---- прогнозы риска ------------------------------------------------

    /**
     * Засчитывает прогноз: [guess] — выбранная ступень или null, если время вышло.
     * Очки идут и в забег, и в профиль; серия считается внутри забега.
     */
    fun predict(chance: Double, guess: RiskBand?, seconds: Double): Prediction {
        val before = runRisk
        val rankBefore = profile.rank
        runRisk = Intuition.score(before, chance, guess, seconds)
        val gained = runRisk.points - before.points
        val exact = runRisk.exact > before.exact

        val total = profile.risk
        profile.risk = RiskStats(
            asked = total.asked + 1,
            exact = total.exact + if (exact) 1 else 0,
            points = total.points + gained,
            streak = runRisk.streak,
            bestStreak = maxOf(total.bestStreak, runRisk.streak),
            bias = total.bias + runRisk.bias - before.bias,
        )

        val find = if (exact) Intuition.find(runRisk.streak, rng) else null
        when (find) {
            is Find.Coins -> gold += find.amount
            is Find.Ward -> battle?.active?.let { it.shield += find.amount }
            null -> Unit
        }

        val opened = profile.award(
            buildList {
                if (exact) add(Achievement.FIRST)
                if (exact && seconds < 3.0) add(Achievement.COOL)
                if (runRisk.streak >= 5) add(Achievement.STREAK)
                if (profile.risk.exact >= 20) add(Achievement.EYE)
            },
        )
        runAchievements = runAchievements + opened
        saveProfile()
        save()
        return Prediction(
            chance = chance,
            guess = guess,
            points = gained,
            streak = runRisk.streak,
            fast = exact && Intuition.isFast(seconds),
            find = find,
            opened = opened,
            rankUp = profile.rank.takeIf { it != rankBefore },
        )
    }

    private fun awardForRun(row: Int, won: Boolean) {
        runAchievements = runAchievements + profile.award(
            buildList {
                if (row >= 5) add(Achievement.DEPTH)
                if (won) add(Achievement.DEVOURER)
                if (runRisk.asked >= 10 && runRisk.accuracy >= 70) add(Achievement.SOBER)
            },
        )
    }

    fun toggleRisk() {
        profile.askRisk = !profile.askRisk
        saveProfile()
    }

    fun toggleSound() {
        profile.soundOn = !profile.soundOn
        saveProfile()
    }

    // ---- лавка ---------------------------------------------------------

    fun canAfford(offer: ShopOffer) = gold >= offer.price

    fun buy(offer: ShopOffer) {
        if (!canAfford(offer)) return
        when (offer) {
            is ShopOffer.Trinket -> {
                if (offer.relic in relics) return
                relics += offer.relic
            }

            is ShopOffer.Hire -> {
                if (party.size >= Encounters.MAX_PARTY) return
                val hero = hire(offer.type)
                party += hero
                notice = rolledNotice(hero)
            }

            ShopOffer.Mend -> party.forEach { it.heal(it.maxHp) }
            ShopOffer.Whetstone -> party.forEach { it.bonusAtk += 2 }
        }
        gold -= offer.price
        shop = shop - offer
        save()
    }

    /** Новый боец в отряд. Благословенные кости бросают здоровье дважды. */
    private fun hire(type: UnitType): Hero =
        Hero.recruit(nextHeroUid++, type, rng, twice = Relic.BLESSED in relicSet)

    /** Каждый новый ход в бою пишет сохранение: процесс могут убить в любой момент. */
    private fun watch(battle: BattleState) {
        battle.onTurnStart = { save() }
    }

    /** «Нанят Лучник: на костях 2к6+11 выпало 21 HP» — удача видна сразу. */
    private fun rolledNotice(hero: Hero): String =
        "Нанят ${hero.type.name}: на костях ${hero.type.hp} выпало ${hero.baseHp} HP"

    fun leaveShop() {
        shop = emptyList()
        notice = "Лавка закрылась за спиной"
        openNextChoices(currentNodeId?.let { map.nodes[it] })
    }

    private fun openNextChoices(node: MapNode?) {
        available.clear()
        if (node != null) available += node.next.distinct()
        screen = Screen.MAP
        save()
    }

    // ---- сохранение ----------------------------------------------------

    /** Пишет состояние забега на диск. Вызывается после каждого перехода. */
    internal fun save() {
        val store = storage ?: return
        if (screen == Screen.MENU || screen == Screen.GAME_OVER || screen == Screen.RUN_WON) return
        store.write(Storage.RUN, SaveCodec.encodeRun(this))
        hasSavedRun = true
    }

    internal fun saveProfile() {
        storage?.write(Storage.PROFILE, SaveCodec.encodeProfile(profile))
    }

    private fun clearSave() {
        storage?.delete(Storage.RUN)
        hasSavedRun = false
    }
}

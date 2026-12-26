package io.github.prostagma1.razlom.game

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.random.Random

enum class Screen { MENU, MAP, CONTRACT, BATTLE, REWARD, SHOP, GAME_OVER, RUN_WON }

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

    /** Предложенные перед боем контракты, взятый контракт и расчёт по нему. */
    var offers by mutableStateOf<List<Contract>>(emptyList())
        internal set
    var contract by mutableStateOf<Contract?>(null)
        internal set
    var settlement by mutableStateOf<Settlement?>(null)
        internal set

    /** Контракты этого забега и достижения, взятые за него, — для экрана итогов. */
    var runContracts by mutableStateOf(ContractStats())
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
        map = MapGenerator.generate(rng)
        visited.clear()
        available.clear()
        available += map.rows.first().map { it.id }
        currentNodeId = null
        battle = null
        offers = emptyList()
        contract = null
        settlement = null
        runContracts = ContractStats()
        runAchievements = emptyList()
        rewards = emptyList()
        shop = emptyList()
        unlocked = emptyList()
        notice = "Отряд «${squad.name}» выступает в путь"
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
        settlement = null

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
                val fight = BattleFactory.create(
                    party,
                    Encounters.foesFor(node.kind, node.row, rng),
                    rng,
                    relicSet,
                ).also { watch(it) }
                battle = fight
                contract = null
                offers = Contracts.offers(
                    fight, node.kind, node.row,
                    Encounters.goldFor(node.kind, node.row, relicSet), rng,
                )
                screen = Screen.CONTRACT
            }
        }
        save()
    }

    /** Берёт контракт или, если [choice] пуст, идёт в бой без него. */
    fun signContract(choice: Contract?) {
        if (screen != Screen.CONTRACT) return
        contract = choice
        offers = emptyList()
        screen = Screen.BATTLE
        save()
    }

    /** Вызывается, когда игрок подтвердил исход боя. */
    fun resolveBattle() {
        val state = battle ?: return
        val node = currentNodeId?.let { map.nodes[it] }

        if (state.outcome == Outcome.DEFEAT) {
            unlocked = profile.finishRun(currentRow, won = false)
            settle(state, last = true)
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
        settle(state, last = node?.kind == NodeKind.BOSS)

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

    /**
     * Рассчитывается по контракту после боя. Обычный заработок уже в кошельке:
     * выполненный контракт добавляет к нему, сорванный — удерживает часть.
     * [last] — забег на этом кончился, золото и находки уже ни к чему.
     */
    private fun settle(state: BattleState, last: Boolean) {
        val deal = contract ?: return
        contract = null
        val success = deal.fulfilled(state)
        val rankBefore = profile.rank
        val goldChange = when {
            last -> 0
            success -> deal.bonus
            else -> -minOf(deal.penalty, gold)
        }
        gold += goldChange

        val pointsBefore = runContracts.points
        runContracts = runContracts.with(deal.tier, success, goldChange)
        val gained = runContracts.points - pointsBefore
        // Серия считается внутри забега, поэтому в профиль она копируется, а не копится.
        val total = profile.contracts.with(deal.tier, success, goldChange)
        profile.contracts = total.copy(
            points = profile.contracts.points + gained,
            streak = runContracts.streak,
            bestStreak = maxOf(profile.contracts.bestStreak, runContracts.streak),
        )

        val find = if (success && !last && runContracts.streak % 2 == 0) lucky() else null
        val opened = profile.award(
            buildList {
                if (success) add(Achievement.FIRST_DEAL)
                if (success && deal.tier == Tier.DARING) add(Achievement.DARE)
                if (runContracts.streak >= 3) add(Achievement.DEAL_STREAK)
                if (profile.contracts.totalDone >= 15) add(Achievement.VETERAN)
            },
        )
        runAchievements = runAchievements + opened
        settlement = Settlement(
            contract = deal,
            success = success,
            gold = goldChange,
            points = gained,
            streak = runContracts.streak,
            find = find,
            opened = opened,
            rankUp = profile.rank.takeIf { it != rankBefore },
        )
        saveProfile()
    }

    /** Случайная находка: лечение, если есть кого лечить, или золото. */
    private fun lucky(): String {
        val wounded = party.any { it.hp < it.maxHp }
        if (wounded && rng.nextBoolean()) {
            party.forEach { it.heal(8) }
            return "отряд вылечен на 8 HP"
        }
        val coins = rng.nextInt(10, 21)
        gold += coins
        return "+$coins золота"
    }

    private fun awardForRun(row: Int, won: Boolean) {
        runAchievements = runAchievements + profile.award(
            buildList {
                if (row >= 5) add(Achievement.DEPTH)
                if (won) add(Achievement.DEVOURER)
                if (runContracts.totalTaken >= 4 && runContracts.totalDone == runContracts.totalTaken) {
                    add(Achievement.MEASURE)
                }
            },
        )
    }

    fun toggleSound() {
        profile.soundOn = !profile.soundOn
        saveProfile()
    }

    fun takeReward(reward: Reward) {
        var rolled: String? = null
        settlement = null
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

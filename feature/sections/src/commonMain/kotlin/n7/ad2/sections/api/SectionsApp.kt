package n7.ad2.sections.api

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.Flow
import n7.ad2.core.ui.performance.ResourceUsage
import n7.ad2.drawer.menu.GetMenuInfoUseCase
import n7.ad2.drawer.menu.MenuCards
import n7.ad2.drawer.menu.MenuInfoSource
import n7.ad2.drawer.menu.VOMenu
import n7.ad2.drawer.menu.VOMenuType
import n7.ad2.games.api.GamesFactory
import n7.ad2.games.room.GameMode
import n7.ad2.hero.page.api.ResponseFiles
import n7.ad2.hero.page.api.ResponsesPhone
import n7.ad2.heroes.domain.HeroesData
import n7.ad2.heroes.domain.usecase.GetHeroByNameUseCase
import n7.ad2.heroes.domain.usecase.GetHeroDescriptionUseCase
import n7.ad2.heroes.domain.usecase.GetHeroesUseCase
import n7.ad2.items.domain.ItemsData
import n7.ad2.news.api.newsFeedViewModel
import n7.ad2.news.domain.NewsData
import n7.ad2.news.domain.PatchesData
import n7.ad2.sections.internal.Page
import n7.ad2.sections.internal.PageStores
import n7.ad2.sections.internal.Route
import n7.ad2.sections.internal.Section
import n7.ad2.sections.internal.SlidingMenuState
import n7.ad2.streams.api.StreamPlayer
import n7.ad2.streams.api.Streams
import n7.ad2.streams.api.StreamsPhone
import n7.ad2.tournaments.domain.TournamentsData

/** @param isJank whether a frame was late since the last time */
class DeviceUsage(val resources: ResourceUsage, val isJank: Boolean)

/** What the sections ask of the phone. */
interface SectionsPhone {
    val io: CoroutineDispatcher

    /** Of the texts, "ru" or "en". */
    val language: String

    /** Of the app, for the menu. */
    val version: String

    // ---- what is kept until the next start

    /** The section that was open the last time. */
    var section: String?

    /** Unix seconds of the newest news the player has seen, null before the first start. */
    var newsSeenAt: Long?

    /** Whether the player has ever opened "My match". */
    var isMatchOpened: Boolean

    // ----

    /** What the device is busy with, a few times a second while somebody listens. */
    val usage: Flow<DeviceUsage>

    /** The text of a file that comes with the app, it fails when there is no such file. */
    fun read(path: String): String

    fun has(path: String): Boolean

    /** What can be loaded again is kept there, the phone may clean it. */
    val cacheFolder: String

    /**
     * The text behind an address, it fails when there is none.
     *
     * @param userAgent a site may give another page to a phone, null - what the phone calls itself
     */
    suspend fun load(url: String, userAgent: String? = null): String

    /** The sound of an ability. [onEnd] is called when it is over or can not be played. */
    fun play(url: String, onEnd: () -> Unit)

    fun stop()

    /** The replies of the heroes. */
    val responseFiles: ResponseFiles
    val responsesPhone: ResponsesPhone
    val streams: StreamsPhone

    /** A new one for every stream. */
    fun streamPlayer(): StreamPlayer

    /** To any chat. */
    fun share(text: String)

    fun log(text: String)
    fun games(getHeroes: GetHeroesUseCase, getHeroByName: GetHeroByNameUseCase, getHeroDescription: GetHeroDescriptionUseCase): GamesFactory
}

/** Lives as long as the app: the system may make the window anew. */
class SectionsApp(internal val phone: SectionsPhone) {

    internal val stores = PageStores()
    internal val menu = SlidingMenuState()
    internal val route = Route(
        start = Section.entries.find { it.name.equals(phone.section, ignoreCase = true) } ?: Section.HEROES,
        onSection = { section ->
            phone.section = section.name
            cards.pick(section.card)
            // the list of the games holds the room: the others would wait for a player who looks at something else
            if (section != Section.GAMES) stores.reset(Section.GAMES)
        },
    )
    internal val heroes = HeroesData(phone::read, { phone.load(it) }, { phone.language }, phone.io, phone::log)
    internal val items = ItemsData(phone::read, phone.io)
    internal val news = NewsData({ phone.load(it) }, phone.io)
    internal val patches = PatchesData({ phone.load(it) }, phone::read, phone::has, "${phone.cacheFolder}/patches", { phone.language }, phone.io)
    internal val tournaments = TournamentsData({ phone.load(it, TournamentsData.USER_AGENT) }, phone.io)
    internal val streams = Streams(phone.streams, phone.io)

    /** One for the list and the articles opened from it. */
    internal val feed by lazy { newsFeedViewModel(news::loadPage) }
    internal val games by lazy { phone.games(heroes.getListedHeroes, heroes.getHeroByName, heroes.getDescription) }

    internal val cards: MenuCards = MenuInfo().let { info ->
        MenuCards(MainScope(), GetMenuInfoUseCase(heroes.getListedHeroes, items.getListedItems, news.getNews, info, phone.io, phone::log), info, menuItems())
    }

    private fun menuItems(): List<VOMenu> =
        listOf(VOMenu(VOMenuType.COMPANION, isNew = !phone.isMatchOpened)) + Section.entries.map { VOMenu(it.card, isSelected = it == route.section) }

    internal fun openCard(card: VOMenuType) {
        val section = Section.entries.find { it.card == card }
        if (section != null) return route.pick(section)
        cards.onCompanionOpened()
        route.open(Page.MyMatch)
    }

    /** Over the list of the heroes or over "My match", which goes on under it. */
    fun openDraft() = route.open(Page.Draft)

    /**
     * What the scripts of iosApp look at, without the menu: "companion", "draft", "hero/Axe", "hero/Axe/guide", "item/blink_dagger", "patch/7.42a", "game/xo",
     * "stream/monstercat" or "match/https://dota2.ru/…". An empty one is the section itself.
     */
    fun open(page: String) {
        menu.openAtOnce()
        val name = page.substringAfter('/')
        when (page.substringBefore('/')) {
            "companion" -> openCard(VOMenuType.COMPANION)
            "draft" -> openDraft()
            "hero" -> route.open(Page.Hero(name.substringBefore('/'), isGuideFirst = name.endsWith("/guide")))
            "item" -> route.open(Page.Item(name))
            "patch" -> route.open(Page.Patch(name))
            "game" -> route.openGame(name, GameMode.SOLO)
            "stream" -> route.open(Page.Stream(name))
            "match" -> route.open(Page.Match(name))
        }
    }

    private inner class MenuInfo : MenuInfoSource {
        override suspend fun getLiveMatchesCount(): Int = tournaments.countLiveMatches()
        override suspend fun getViewersCount(): Int = streams.viewersCount()
        override suspend fun getNewsSeenAt(): Long? = phone.newsSeenAt
        override suspend fun setNewsSeenAt(seconds: Long) {
            phone.newsSeenAt = seconds
        }

        override suspend fun isCompanionOpened(): Boolean = phone.isMatchOpened
        override suspend fun setCompanionOpened() {
            phone.isMatchOpened = true
        }
    }
}

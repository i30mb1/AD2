package n7.ad2.sections.api

import kotlinx.coroutines.CoroutineDispatcher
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
import n7.ad2.sections.internal.NewsPart
import n7.ad2.sections.internal.Page
import n7.ad2.sections.internal.PageStores
import n7.ad2.sections.internal.Route
import n7.ad2.sections.internal.Section
import n7.ad2.streams.api.StreamPlayer
import n7.ad2.streams.api.Streams
import n7.ad2.streams.api.StreamsPhone
import n7.ad2.tournaments.domain.TournamentsData

/** What the sections ask of the phone. */
interface SectionsPhone {
    val io: CoroutineDispatcher

    /** Of the texts, "ru" or "en". */
    val language: String

    /** The section that was open the last time, it is kept here. */
    var section: String?

    /** The text of a file that comes with the app, it fails when there is no such file. */
    fun read(path: String): String

    fun has(path: String): Boolean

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
    internal val route = Route(
        start = Section.entries.find { it.name.equals(phone.section, ignoreCase = true) } ?: Section.HEROES,
        onSection = { section ->
            phone.section = section.name
            // the list of the games holds the room: the others would wait for a player who looks at something else
            if (section != Section.GAMES) stores.reset(Page.Root(Section.GAMES))
        },
    )
    internal val heroes = HeroesData(phone::read, { phone.load(it) }, { phone.language }, phone.io, phone::log)
    internal val items = ItemsData(phone::read, phone.io)
    internal val news = NewsData({ phone.load(it) }, phone.io)
    internal val tournaments = TournamentsData({ phone.load(it, TournamentsData.USER_AGENT) }, phone.io)
    internal val streams = Streams(phone.streams, phone.io)

    /** One for the list and the articles opened from it. */
    internal val feed by lazy { newsFeedViewModel(news::loadPage) }
    internal val games by lazy { phone.games(heroes.getListedHeroes, heroes.getHeroByName, heroes.getDescription) }

    /** What iosApp/check.sh looks at: "hero/Axe", "item/blink_dagger", "game/xo", "stream/monstercat", "match/https://dota2.ru/…" or "part/STREAMS" of the news. */
    fun open(page: String) {
        val name = page.substringAfter('/')
        when (page.substringBefore('/')) {
            "hero" -> route.open(Page.Hero(name))
            "item" -> route.open(Page.Item(name))
            "game" -> route.openGame(name, GameMode.SOLO)
            "stream" -> route.open(Page.Stream(name))
            "match" -> route.open(Page.Match(name))
            "part" -> route.newsPart = NewsPart.valueOf(name)
        }
    }
}

package n7.ad2.drawer.internal.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import n7.ad2.app.logger.Logger
import n7.ad2.apppreference.Preference
import n7.ad2.coroutines.DispatchersProvider
import n7.ad2.drawer.internal.data.remote.SettingsApi
import n7.ad2.drawer.internal.data.remote.model.Menu
import n7.ad2.drawer.internal.data.remote.model.Settings
import n7.ad2.drawer.menu.MenuInfoSource
import n7.ad2.drawer.menu.VOMenu
import n7.ad2.drawer.menu.VOMenuType
import javax.inject.Inject

internal class GetMenuItemsUseCase @Inject constructor(
    private val preference: Preference,
    private val settingsApi: SettingsApi,
    private val source: MenuInfoSource,
    private val logger: Logger,
    private val dispatchers: DispatchersProvider,
) {

    private val defaultMenu = listOf(
        Menu(VOMenuType.HEROES),
        Menu(VOMenuType.ITEMS),
        Menu(VOMenuType.NEWS),
        Menu(VOMenuType.TOURNAMENTS),
        Menu(VOMenuType.STREAMS),
        Menu(VOMenuType.GAMES),
    )

    operator fun invoke(): Flow<List<VOMenu>> = flow {
//        error("use local settings")
        if (preference.isNeedToUpdateSettings()) {
            val newSettings = settingsApi.getSettings()
            preference.saveSettings(Json.encodeToString(newSettings))
            emit(newSettings)
        } else {
            emit(Json.decodeFromString<Settings>(preference.getSettings()) ?: error("could not convert settings from Json"))
        }
    }.catch { error ->
        logger.log("could not load settings (${error.message})")
        emit(Settings(defaultMenu))
    }.map { settings ->
        val menuFromServer = settings.menu ?: error("sorry we fucked up...")
        // old versions show an unknown type as a broken row, so the server never sends this one and the app adds it itself
        val fullMenu = listOf(Menu(VOMenuType.COMPANION)) + menuFromServer.filter { menu -> menu.type != VOMenuType.COMPANION }
        val isCompanionOpened = source.isCompanionOpened()
        fullMenu.map { menu ->
            VOMenu(
                type = menu.type,
                isEnable = menu.isEnable && menu.type != VOMenuType.UNKNOWN,
                isSelected = menu.type == VOMenuType.HEROES,
                isNew = menu.type == VOMenuType.COMPANION && !isCompanionOpened,
            )
        }
    }.flowOn(dispatchers.Default)
}

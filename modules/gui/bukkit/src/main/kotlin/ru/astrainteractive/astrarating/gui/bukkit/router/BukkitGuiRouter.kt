@file:Suppress("FieldDependencyConstruction")

package ru.astrainteractive.astrarating.gui.bukkit.router

import ru.astrainteractive.astralibs.menu.core.openMenu
import ru.astrainteractive.astrarating.core.di.CoreModule
import ru.astrainteractive.astrarating.gui.api.rating.player.di.RatingPlayerModule
import ru.astrainteractive.astrarating.gui.api.rating.ranking.di.RatingPlayersModule
import ru.astrainteractive.astrarating.gui.api.router.api.GuiRouter
import ru.astrainteractive.astrarating.gui.bukkit.item.api.ButtonItemResolver
import ru.astrainteractive.astrarating.gui.bukkit.rating.player.gui.PlayerRatingsGUI
import ru.astrainteractive.astrarating.gui.bukkit.rating.ranking.gui.RatingsGUI
import ru.astrainteractive.klibs.mikro.core.logging.JUtiltLogger
import ru.astrainteractive.klibs.mikro.core.logging.Logger

internal class BukkitGuiRouter(
    private val coreModule: CoreModule,
    private val ratingPlayerModule: RatingPlayerModule,
    private val ratingPlayersModule: RatingPlayersModule,
    private val buttonItemResolver: ButtonItemResolver
) : GuiRouter,
    Logger by JUtiltLogger("AstraRating-BukkitGuiRouter") {
    override fun navigate(route: GuiRouter.Route) {
        route.inventoryOwner.openMenu(
            scope = coreModule.mainScope,
            mainDispatcher = coreModule.dispatchers.Main,
            logger = this
        ) { player ->
            when (route) {
                is GuiRouter.Route.AllRatings -> RatingsGUI(
                    player = player,
                    ratingPlayersComponent = ratingPlayersModule.buildAllRatingsComponent(),
                    router = this@BukkitGuiRouter,
                    configKrate = coreModule.configKrate,
                    translationKrate = coreModule.translationKrate,
                    buttonItemResolver = buttonItemResolver,
                    dispatchers = coreModule.dispatchers
                )

                is GuiRouter.Route.PlayerRating -> PlayerRatingsGUI(
                    selectedPlayerName = route.selectedPlayerName,
                    player = player,
                    ratingPlayerComponent = ratingPlayerModule.buildPlayerRatingsComponent(
                        playerName = route.selectedPlayerName,
                        playerUUID = route.selectedPlayerUUID
                    ),
                    router = this@BukkitGuiRouter,
                    configKrate = coreModule.configKrate,
                    translationKrate = coreModule.translationKrate,
                    buttonItemResolver = buttonItemResolver,
                    dispatchers = coreModule.dispatchers
                )
            }
        }
    }
}

package ru.astrainteractive.astrarating.gui.bukkit.di

import ru.astrainteractive.astralibs.server.plugin.PluginStatusProvider
import ru.astrainteractive.astrarating.core.di.CoreModule
import ru.astrainteractive.astrarating.gui.api.di.GuiModule
import ru.astrainteractive.astrarating.gui.api.rating.player.di.RatingPlayerModule
import ru.astrainteractive.astrarating.gui.api.rating.ranking.di.RatingPlayersModule
import ru.astrainteractive.astrarating.gui.api.router.api.GuiRouter
import ru.astrainteractive.astrarating.gui.bukkit.item.di.BukkitItemModule
import ru.astrainteractive.astrarating.gui.bukkit.router.BukkitGuiRouter

class GuiBukkitModule(
    coreModule: CoreModule,
    ratingPlayerModule: RatingPlayerModule,
    ratingPlayersModule: RatingPlayersModule,
    pluginStatusProvider: PluginStatusProvider
) : GuiModule {
    private val itemModule = BukkitItemModule(pluginStatusProvider = pluginStatusProvider)

    override val router: GuiRouter = BukkitGuiRouter(
        coreModule = coreModule,
        ratingPlayerModule = ratingPlayerModule,
        ratingPlayersModule = ratingPlayersModule,
        buttonItemResolver = itemModule.buttonItemResolver
    )
}

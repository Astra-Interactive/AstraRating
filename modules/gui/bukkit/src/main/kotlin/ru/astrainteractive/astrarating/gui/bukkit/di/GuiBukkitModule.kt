package ru.astrainteractive.astrarating.gui.bukkit.di

import ru.astrainteractive.astralibs.skin.api.SkinRepository
import ru.astrainteractive.astralibs.skin.menu.DefaultMenuSkinBinderFactory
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
    skinRepository: SkinRepository
) : GuiModule {
    private val itemModule = BukkitItemModule()

    override val router: GuiRouter = BukkitGuiRouter(
        coreModule = coreModule,
        ratingPlayerModule = ratingPlayerModule,
        ratingPlayersModule = ratingPlayersModule,
        buttonItemResolver = itemModule.buttonItemResolver,
        menuSkinBinderFactory = DefaultMenuSkinBinderFactory(skinRepository = skinRepository)
    )
}

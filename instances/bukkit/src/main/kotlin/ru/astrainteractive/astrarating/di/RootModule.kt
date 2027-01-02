@file:Suppress("RootModuleConstruction")

package ru.astrainteractive.astrarating.di

import kotlinx.coroutines.launch
import ru.astrainteractive.astralibs.command.api.brigadier.command.MultiplatformCommand
import ru.astrainteractive.astralibs.command.api.brigadier.command.PaperMultiplatformCommands
import ru.astrainteractive.astralibs.command.api.registrar.PaperCommandRegistrarContext
import ru.astrainteractive.astralibs.coroutines.DefaultBukkitDispatchers
import ru.astrainteractive.astralibs.lifecycle.Lifecycle
import ru.astrainteractive.astralibs.lifecycle.LifecyclePlugin
import ru.astrainteractive.astralibs.server.bridge.BukkitPlatformServer
import ru.astrainteractive.astralibs.server.bridge.PlatformServer
import ru.astrainteractive.astralibs.skin.api.CachedSkinSource
import ru.astrainteractive.astralibs.skin.model.SkinOwner
import ru.astrainteractive.astralibs.skin.util.createSkinSource
import ru.astrainteractive.astralibs.skin.util.toCached
import ru.astrainteractive.astrarating.command.di.CommandsModule
import ru.astrainteractive.astrarating.core.di.BukkitModule
import ru.astrainteractive.astrarating.core.di.CoreModule
import ru.astrainteractive.astrarating.data.exposed.di.ExposedModule
import ru.astrainteractive.astrarating.data.exposed.model.DbRatingConfiguration
import ru.astrainteractive.astrarating.data.exposed.rating.di.RatingStorageModule
import ru.astrainteractive.astrarating.event.di.EventModule
import ru.astrainteractive.astrarating.gui.api.di.GuiModule
import ru.astrainteractive.astrarating.gui.api.rating.change.di.RatingChangeModule
import ru.astrainteractive.astrarating.gui.api.rating.player.di.RatingPlayerModule
import ru.astrainteractive.astrarating.gui.api.rating.ranking.di.RatingPlayersModule
import ru.astrainteractive.astrarating.gui.bukkit.di.GuiBukkitModule
import ru.astrainteractive.astrarating.integration.papi.di.PapiModule
import ru.astrainteractive.klibs.mikro.core.coroutines.propagateCancellationException
import java.util.UUID

internal class RootModule(plugin: LifecyclePlugin) {
    private val platformServer: PlatformServer by lazy { BukkitPlatformServer() }

    private val coreModule: CoreModule by lazy {
        CoreModule(
            dataFolder = plugin.dataFolder,
            dispatchers = DefaultBukkitDispatchers(plugin),
            multiplatformCommand = MultiplatformCommand(PaperMultiplatformCommands()),
        )
    }
    private val bukkitModule: BukkitModule by lazy {
        BukkitModule(plugin)
    }

    private val skinSource: CachedSkinSource by lazy {
        plugin
            .createSkinSource()
            .toCached(pluginsDirectory = plugin.server.pluginsFolder)
    }

    private val exposedModule: ExposedModule by lazy {
        ExposedModule(
            stringFormat = coreModule.yamlStringFormat,
            dataFolder = bukkitModule.plugin.dataFolder,
            defaultConfig = ::DbRatingConfiguration
        )
    }

    private val ratingStorageModule: RatingStorageModule by lazy {
        RatingStorageModule(
            databaseFlow = exposedModule.databaseFlow,
            databaseMutex = exposedModule.databaseMutex,
            coroutineScope = coreModule.ioScope,
            platformServer = platformServer,
            configKrate = coreModule.configKrate
        )
    }

    private val papiModule: PapiModule by lazy {
        PapiModule(
            ratingCache = ratingStorageModule.ratingCache,
            dataFolder = bukkitModule.plugin.dataFolder,
            yamlStringFormat = coreModule.yamlStringFormat
        )
    }

    private val ratingChangeModule: RatingChangeModule by lazy {
        RatingChangeModule(
            ratingRepository = ratingStorageModule.ratingRepository,
            astraRatingConfigKrate = coreModule.configKrate
        )
    }

    private val ratingPlayerModule: RatingPlayerModule by lazy {
        RatingPlayerModule(
            ratingRepository = ratingStorageModule.ratingRepository,
            dispatchers = coreModule.dispatchers,
            skinSource = skinSource
        )
    }

    private val ratingPlayersModule: RatingPlayersModule by lazy {
        RatingPlayersModule(
            ratedUsersCache = ratingStorageModule.ratedUsersCache,
            dispatchers = coreModule.dispatchers,
            skinSource = skinSource
        )
    }

    private val guiModule: GuiModule by lazy {
        GuiBukkitModule(
            coreModule = coreModule,
            ratingPlayerModule = ratingPlayerModule,
            ratingPlayersModule = ratingPlayersModule
        )
    }

    private val eventModule: EventModule by lazy {
        EventModule(
            coreModule = coreModule,
            ratingRepository = ratingStorageModule.ratingRepository,
            ratingCache = ratingStorageModule.ratingCache,
            bukkitModule = bukkitModule
        )
    }

    private val commandsModule: CommandsModule by lazy {
        CommandsModule(
            coreModule = coreModule,
            guiModule = guiModule,
            ratingChangeModule = ratingChangeModule,
            commandRegistrarContext = PaperCommandRegistrarContext(
                mainScope = coreModule.unconfinedScope,
                plugin = plugin
            ),
            lifecyclePlugin = plugin,
            platformServer = platformServer
        )
    }
    private val lifecycles: List<Lifecycle>
        get() = listOf(
            coreModule.lifecycle,
            bukkitModule.lifecycle,
            exposedModule.lifecycle,
            ratingStorageModule.lifecycle,
            commandsModule.lifecycle,
            eventModule.lifecycle,
            papiModule.lifecycle,
        )

    val lifecycle: Lifecycle = Lifecycle.Lambda(
        onEnable = {
            lifecycles.forEach(Lifecycle::onEnable)
            coreModule.ioScope.launch {
                val owners = ratingStorageModule.ratedUsersCache
                    .fetchUsersTotalRating()
                    .mapNotNull { ratedUser ->
                        val uuid = runCatching { UUID.fromString(ratedUser.user.minecraftUUID) }
                            .propagateCancellationException()
                            .getOrNull()
                            ?: return@mapNotNull null
                        SkinOwner(uuid = uuid, name = ratedUser.user.minecraftName)
                    }
                owners.forEach { owner -> skinSource.loadSkin(owner) }
            }
        },
        onReload = { lifecycles.forEach(Lifecycle::onReload) },
        onDisable = { lifecycles.forEach(Lifecycle::onDisable) },
    )
}

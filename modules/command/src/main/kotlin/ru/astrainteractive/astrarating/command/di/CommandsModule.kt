package ru.astrainteractive.astrarating.command.di

import ru.astrainteractive.astralibs.command.api.exception.CommandExceptionHandler
import ru.astrainteractive.astralibs.command.api.exception.DefaultCommandExceptionHandler
import ru.astrainteractive.astralibs.command.api.registrar.CommandRegistrarContext
import ru.astrainteractive.astralibs.command.api.registrar.registerWhenReady
import ru.astrainteractive.astralibs.command.api.reload.reloadCommand
import ru.astrainteractive.astralibs.lifecycle.Lifecycle
import ru.astrainteractive.astralibs.server.bridge.PlatformServer
import ru.astrainteractive.astrarating.command.rating.command.RatingCommandExecutor
import ru.astrainteractive.astrarating.command.rating.command.RatingLiteralArgumentBuilder
import ru.astrainteractive.astrarating.core.di.CoreModule
import ru.astrainteractive.astrarating.core.settings.model.AstraRatingPermission
import ru.astrainteractive.astrarating.gui.api.di.GuiModule
import ru.astrainteractive.astrarating.gui.api.rating.change.di.RatingChangeModule
import ru.astrainteractive.klibs.mikro.core.logging.JUtiltLogger
import ru.astrainteractive.klibs.mikro.core.logging.Logger

@Suppress("LongParameterList")
class CommandsModule(
    private val commandRegistrarContext: CommandRegistrarContext,
    lifecyclePlugin: Lifecycle,
    private val coreModule: CoreModule,
    guiModule: GuiModule,
    platformServer: PlatformServer,
    ratingChangeModule: RatingChangeModule,
) : Logger by JUtiltLogger("AstraRating-CommandsModule") {
    private val commandExceptionHandler: CommandExceptionHandler = DefaultCommandExceptionHandler(
        multiplatformCommand = coreModule.multiplatformCommand,
        messagesProvider = { coreModule.translationKrate.cachedValue.commandError },
        logger = this
    )

    private val multiplatformCommand = coreModule.multiplatformCommand
        .withFailureHandler(commandExceptionHandler::onFailure)

    private val nodes = listOf(
        multiplatformCommand.reloadCommand(
            alias = "aratingreload",
            permission = AstraRatingPermission.Reload,
            lifecycle = lifecyclePlugin,
            messagesProvider = { coreModule.translationKrate.cachedValue.reload }
        ),
        RatingLiteralArgumentBuilder(
            ratingCommandExecutor = RatingCommandExecutor(
                addRatingUseCase = ratingChangeModule.addRatingUseCase,
                translationKrate = coreModule.translationKrate,
                coroutineScope = coreModule.ioScope,
                dispatchers = coreModule.dispatchers,
                router = guiModule.router
            ),
            multiplatformCommand = multiplatformCommand,
            platformServer = platformServer,
        ).build()
    )
    val lifecycle: Lifecycle by lazy {
        Lifecycle.Lambda(
            onEnable = {
                commandRegistrarContext.registerWhenReady(nodes, coreModule.unconfinedScope)
            }
        )
    }
}

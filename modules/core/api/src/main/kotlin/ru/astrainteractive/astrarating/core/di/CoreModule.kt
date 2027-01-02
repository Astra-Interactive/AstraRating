package ru.astrainteractive.astrarating.core.di

import kotlinx.coroutines.CoroutineScope
import kotlinx.serialization.StringFormat
import ru.astrainteractive.astralibs.command.api.brigadier.command.MultiplatformCommand
import ru.astrainteractive.astralibs.coroutines.CoroutineScopes
import ru.astrainteractive.astralibs.coroutines.DefaultCoroutineScopes
import ru.astrainteractive.astralibs.lifecycle.Lifecycle
import ru.astrainteractive.astralibs.lifecycle.compositeLifecycle
import ru.astrainteractive.astralibs.util.YamlStringFormat
import ru.astrainteractive.astralibs.util.parseOrWriteIntoDefault
import ru.astrainteractive.astrarating.core.settings.migration.migrateConfigToSnakeCase
import ru.astrainteractive.astrarating.core.settings.model.AstraRatingConfig
import ru.astrainteractive.astrarating.core.settings.model.AstraRatingTranslation
import ru.astrainteractive.klibs.kstorage.api.asStateFlowMutableKrate
import ru.astrainteractive.klibs.kstorage.api.impl.DefaultMutableKrate
import ru.astrainteractive.klibs.mikro.core.dispatchers.KotlinDispatchers
import ru.astrainteractive.klibs.mikro.core.logging.JUtiltLogger
import ru.astrainteractive.klibs.mikro.core.logging.Logger
import java.io.File

class CoreModule(
    dataFolder: File,
    val dispatchers: KotlinDispatchers,
    val multiplatformCommand: MultiplatformCommand,
) : Logger by JUtiltLogger("AstraRating-CoreModule") {

    val yamlStringFormat: StringFormat by lazy {
        YamlStringFormat.withPropertyPolymorphism()
    }
    val translationKrate = DefaultMutableKrate(
        factory = ::AstraRatingTranslation,
        loader = {
            yamlStringFormat.parseOrWriteIntoDefault(
                file = dataFolder.resolve("translations.yml"),
                default = ::AstraRatingTranslation,
                logger = this
            )
        }
    ).asStateFlowMutableKrate()

    val configKrate = DefaultMutableKrate(
        factory = ::AstraRatingConfig,
        loader = {
            val configFile = dataFolder.resolve("config.yml")
            migrateConfigToSnakeCase(configFile)
            yamlStringFormat.parseOrWriteIntoDefault(
                file = configFile,
                default = ::AstraRatingConfig,
                logger = this
            )
        }
    ).asStateFlowMutableKrate()

    private val coroutineScopes: CoroutineScopes = DefaultCoroutineScopes(dispatchers = dispatchers, logger = this)

    val ioScope: CoroutineScope
        get() = coroutineScopes.ioScope
    val mainScope: CoroutineScope
        get() = coroutineScopes.mainScope
    val unconfinedScope: CoroutineScope
        get() = coroutineScopes.unconfinedScope

    val lifecycle: Lifecycle by lazy {
        compositeLifecycle(
            coroutineScopes,
            Lifecycle.Lambda(
                onReload = {
                    configKrate.getValue()
                    translationKrate.getValue()
                }
            ),
            logger = this
        )
    }
}

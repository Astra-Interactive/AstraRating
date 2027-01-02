package ru.astrainteractive.astrarating.integration.papi.di

import kotlinx.serialization.StringFormat
import ru.astrainteractive.astralibs.expansion.PlaceholderExpansionFacade
import ru.astrainteractive.astralibs.expansion.asLifecycle
import ru.astrainteractive.astralibs.lifecycle.Lifecycle
import ru.astrainteractive.astralibs.lifecycle.asLifecycle
import ru.astrainteractive.astralibs.server.plugin.PluginStatusProvider
import ru.astrainteractive.astralibs.util.parseOrWriteIntoDefault
import ru.astrainteractive.astrarating.data.dao.rating.api.RatingCache
import ru.astrainteractive.astrarating.integration.papi.placeholder.expansion.ColorPlaceholder
import ru.astrainteractive.astrarating.integration.papi.placeholder.expansion.RatingAmountPlaceholder
import ru.astrainteractive.astrarating.integration.papi.placeholder.expansion.RatingPlaceholderExpansion
import ru.astrainteractive.astrarating.integration.papi.placeholder.model.PapiConfig
import ru.astrainteractive.klibs.kstorage.api.asStateFlowMutableKrate
import ru.astrainteractive.klibs.kstorage.api.impl.DefaultMutableKrate
import ru.astrainteractive.klibs.mikro.core.logging.JUtiltLogger
import ru.astrainteractive.klibs.mikro.core.logging.Logger
import java.io.File

class PapiModule(
    ratingCache: RatingCache,
    dataFolder: File,
    yamlStringFormat: StringFormat,
    private val pluginStatusProvider: PluginStatusProvider
) : Logger by JUtiltLogger("AstraRating-PapiModule") {
    private val papiConfiguration = DefaultMutableKrate(
        factory = ::PapiConfig,
        loader = {
            yamlStringFormat.parseOrWriteIntoDefault(
                file = dataFolder.resolve("papi.yml"),
                default = ::PapiConfig,
                logger = this
            )
        }
    ).asStateFlowMutableKrate()

    private val placeholderFacade: PlaceholderExpansionFacade by lazy {
        RatingPlaceholderExpansion(
            placeholders = listOf(
                RatingAmountPlaceholder(ratingCache = ratingCache),
                ColorPlaceholder(ratingCache = ratingCache, papiConfigKrate = papiConfiguration)
            )
        )
    }

    val lifecycle: Lifecycle by lazy {
        buildList {
            if (pluginStatusProvider.isPluginEnabled("PlaceholderAPI")) {
                add(placeholderFacade.asLifecycle(pluginStatusProvider))
            }
            add(Lifecycle.Lambda(onReload = { papiConfiguration.getValue() }))
        }.asLifecycle(logger = this)
    }
}

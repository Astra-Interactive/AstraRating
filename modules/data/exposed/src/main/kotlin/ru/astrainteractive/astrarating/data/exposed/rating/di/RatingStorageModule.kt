package ru.astrainteractive.astrarating.data.exposed.rating.di

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.sync.Mutex
import org.jetbrains.exposed.v1.jdbc.Database
import ru.astrainteractive.astralibs.lifecycle.Lifecycle
import ru.astrainteractive.astralibs.server.bridge.PlatformServer
import ru.astrainteractive.astrarating.core.settings.model.AstraRatingConfig
import ru.astrainteractive.astrarating.data.dao.rating.api.RatedUsersCache
import ru.astrainteractive.astrarating.data.dao.rating.api.RatingCache
import ru.astrainteractive.astrarating.data.dao.rating.api.RatingRepository
import ru.astrainteractive.astrarating.data.exposed.rating.Cache4kRatedUsersCache
import ru.astrainteractive.astrarating.data.exposed.rating.Cache4kRatingCache
import ru.astrainteractive.astrarating.data.exposed.rating.CacheRefreshingRatingRepository
import ru.astrainteractive.astrarating.data.exposed.rating.ExposedRatingRepository
import ru.astrainteractive.astrarating.data.exposed.rating.warmup.RatingCacheWarmUp
import ru.astrainteractive.klibs.kstorage.api.CachedKrate
import kotlin.time.Clock

class RatingStorageModule(
    databaseFlow: Flow<Database>,
    databaseMutex: Mutex,
    coroutineScope: CoroutineScope,
    platformServer: PlatformServer,
    configKrate: CachedKrate<AstraRatingConfig>
) {

    private val exposedRatingRepository: RatingRepository by lazy {
        ExposedRatingRepository(
            databaseFlow = databaseFlow,
            databaseMutex = databaseMutex,
            clock = Clock.System,
            configKrate = configKrate
        )
    }

    val ratingCache: RatingCache by lazy {
        Cache4kRatingCache(ratingRepository = exposedRatingRepository, scope = coroutineScope)
    }

    val ratedUsersCache: RatedUsersCache by lazy {
        Cache4kRatedUsersCache(ratingRepository = exposedRatingRepository, coroutineScope = coroutineScope)
    }

    val ratingRepository: RatingRepository by lazy {
        CacheRefreshingRatingRepository(ratingRepository = exposedRatingRepository, ratingCache = ratingCache)
    }

    private val ratingCacheWarmUp by lazy {
        RatingCacheWarmUp(
            platformServer = platformServer,
            ratingCache = ratingCache,
            ioScope = coroutineScope
        )
    }

    @Suppress("TrivialLambdaReference")
    val lifecycle: Lifecycle = Lifecycle.Lambda(
        onEnable = {
            databaseFlow
                .onEach { _ ->
                    ratingCache.clear()
                    ratedUsersCache.clear()
                    ratingCacheWarmUp.onEnable()
                }
                .launchIn(coroutineScope)
        },
        onDisable = {
            ratingCache.clear()
            ratedUsersCache.clear()
        }
    )
}

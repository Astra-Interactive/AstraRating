package ru.astrainteractive.astrarating.data.exposed.rating

import kotlinx.coroutines.CoroutineScope
import ru.astrainteractive.astrarating.data.dao.rating.api.RatedUsersCache
import ru.astrainteractive.astrarating.data.dao.rating.api.RatingRepository
import ru.astrainteractive.astrarating.data.dao.rating.model.RatedUser
import ru.astrainteractive.astrarating.data.exposed.rating.api.RefreshingCacheSource
import kotlin.time.Duration.Companion.seconds

internal class Cache4kRatedUsersCache(
    ratingRepository: RatingRepository,
    coroutineScope: CoroutineScope
) : RatedUsersCache {
    private val cache = RefreshingCache<Unit, List<RatedUser>>(
        expiresAfterAccess = 30.seconds,
        updateAfterAccess = 10.seconds,
        maximumSize = 1L,
        coroutineScope = coroutineScope,
        source = RefreshingCacheSource { _ -> ratingRepository.fetchUsersTotalRating().getOrNull() }
    )

    override suspend fun fetchUsersTotalRating(): List<RatedUser> {
        return cache.load(Unit).orEmpty()
    }

    override fun clear() {
        cache.invalidateAll()
    }
}

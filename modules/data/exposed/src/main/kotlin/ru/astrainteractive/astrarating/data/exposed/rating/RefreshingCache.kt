package ru.astrainteractive.astrarating.data.exposed.rating

import io.github.reactivecircus.cache4k.Cache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.astrainteractive.astrarating.data.exposed.rating.api.RefreshingCacheSource
import kotlin.time.Duration
import kotlin.time.TimeSource

internal class RefreshingCache<K : Any, V : Any>(
    private val expiresAfterAccess: Duration = Duration.INFINITE,
    private val expireAfterWrite: Duration = Duration.INFINITE,
    private val maximumSize: Long = Long.MAX_VALUE,
    private val updateAfterAccess: Duration = Duration.INFINITE,
    private val coroutineScope: CoroutineScope,
    private val source: RefreshingCacheSource<K, V>
) {
    private val cache = MutableStateFlow(buildCache())

    private fun buildCache(): Cache<K, Entry<V>> {
        return Cache.Builder<K, Entry<V>>()
            .maximumCacheSize(maximumSize)
            .expireAfterAccess(expiresAfterAccess)
            .expireAfterWrite(expireAfterWrite)
            .build()
    }

    private suspend fun refreshAndGet(key: K): V? {
        val targetCache = cache.value
        return source.fetch(key)?.let { updated ->
            val entry = Entry(updated)
            targetCache.put(key, entry)
            entry.value
        }
    }

    fun refresh(key: K): Job {
        return coroutineScope.launch {
            refreshAndGet(key)
        }
    }

    fun findCached(key: K): V? {
        val entry = cache.value.get(key)
        if (entry == null || entry.isOlderThan(updateAfterAccess)) refresh(key)
        return entry?.value
    }

    suspend fun load(key: K): V? {
        return findCached(key) ?: refreshAndGet(key)
    }

    fun invalidateAll() {
        cache.update { _ -> buildCache() }
    }

    private class Entry<T : Any>(val value: T) {
        private val cachedAt = TimeSource.Monotonic.markNow()

        fun isOlderThan(duration: Duration): Boolean = cachedAt.elapsedNow() > duration
    }
}

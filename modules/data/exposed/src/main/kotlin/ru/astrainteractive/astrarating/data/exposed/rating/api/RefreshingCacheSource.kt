package ru.astrainteractive.astrarating.data.exposed.rating.api

internal fun interface RefreshingCacheSource<K : Any, V : Any> {
    suspend fun fetch(key: K): V?
}

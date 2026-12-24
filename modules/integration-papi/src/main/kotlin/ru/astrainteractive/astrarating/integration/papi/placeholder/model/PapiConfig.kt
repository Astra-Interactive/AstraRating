package ru.astrainteractive.astrarating.integration.papi.placeholder.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class PapiConfig(
    @SerialName("colorings")
    val colorings: List<Coloring> = emptyList()
)

package ru.astrainteractive.astrarating.integration.papi.placeholder.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal sealed interface Coloring {
    val value: Int
    val color: String

    fun matches(rating: Int): Boolean {
        return when (this) {
            is Equals -> rating == value
            is Less -> rating < value
            is More -> rating > value
        }
    }

    @SerialName("EQUALS")
    @Serializable
    data class Equals(
        @SerialName("value")
        override val value: Int,
        @SerialName("color")
        override val color: String = "#FFFFFF"
    ) : Coloring

    @SerialName("LESS")
    @Serializable
    data class Less(
        @SerialName("value")
        override val value: Int,
        @SerialName("color")
        override val color: String = "#FFFFFF"
    ) : Coloring

    @SerialName("MORE")
    @Serializable
    data class More(
        @SerialName("value")
        override val value: Int,
        @SerialName("color")
        override val color: String = "#FFFFFF"
    ) : Coloring
}

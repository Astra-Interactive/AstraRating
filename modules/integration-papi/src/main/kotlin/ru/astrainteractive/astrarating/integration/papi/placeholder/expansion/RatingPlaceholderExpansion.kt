package ru.astrainteractive.astrarating.integration.papi.placeholder.expansion

import org.bukkit.OfflinePlayer
import ru.astrainteractive.astralibs.expansion.KPlaceholderExpansion
import ru.astrainteractive.astrarating.integration.papi.placeholder.api.RatingPlaceholder

internal class RatingPlaceholderExpansion(
    private val placeholders: List<RatingPlaceholder>
) : KPlaceholderExpansion(
    "erating",
    "RomanMakeev",
    "1.0.0"
) {
    override fun onRequest(player: OfflinePlayer?, params: String): String? {
        player ?: return null
        val placeholder = placeholders.firstOrNull { ratingPlaceholder -> ratingPlaceholder.key == params }
        return placeholder?.asPlaceholder(player.uniqueId).orEmpty()
    }
}

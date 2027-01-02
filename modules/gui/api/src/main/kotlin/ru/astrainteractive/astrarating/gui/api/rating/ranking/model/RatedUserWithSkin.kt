package ru.astrainteractive.astrarating.gui.api.rating.ranking.model

import ru.astrainteractive.astralibs.skin.model.PlayerSkin
import ru.astrainteractive.astrarating.data.dao.rating.model.User

data class RatedUserWithSkin(
    val user: User,
    val ratingTotal: Int,
    val ratingCounts: Long,
    val skin: PlayerSkin?
)

package ru.astrainteractive.astrarating.gui.api.rating.player.model

import ru.astrainteractive.astralibs.skin.model.PlayerSkin
import ru.astrainteractive.astrarating.data.dao.rating.model.UserRating

data class UserRatingWithSkin(
    val rating: UserRating,
    val skin: PlayerSkin?
)

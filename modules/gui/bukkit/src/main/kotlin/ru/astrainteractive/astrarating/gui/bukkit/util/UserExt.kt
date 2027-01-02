package ru.astrainteractive.astrarating.gui.bukkit.util

import ru.astrainteractive.astralibs.skin.model.SkinOwner
import ru.astrainteractive.astrarating.data.dao.rating.model.User
import java.util.UUID

internal fun User.toSkinOwner(): SkinOwner {
    return SkinOwner(uuid = UUID.fromString(minecraftUUID), name = minecraftName)
}

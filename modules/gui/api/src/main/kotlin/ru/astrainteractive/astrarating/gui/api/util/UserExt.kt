package ru.astrainteractive.astrarating.gui.api.util

import ru.astrainteractive.astralibs.skin.model.SkinOwner
import ru.astrainteractive.astrarating.data.dao.rating.model.User
import java.util.UUID

internal fun User.toSkinOwner(): SkinOwner? {
    val uuid = runCatching { UUID.fromString(minecraftUUID) }.getOrNull() ?: return null
    return SkinOwner(uuid = uuid, name = minecraftName)
}

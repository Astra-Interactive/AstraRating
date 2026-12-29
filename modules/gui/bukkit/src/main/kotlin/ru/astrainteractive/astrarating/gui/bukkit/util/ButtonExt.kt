package ru.astrainteractive.astrarating.gui.bukkit.util

import org.bukkit.Material
import org.bukkit.inventory.ItemStack
import ru.astrainteractive.astrarating.core.settings.model.AstraRatingConfig

internal fun AstraRatingConfig.Gui.Buttons.Button.toVanillaItemStack(): ItemStack? {
    if (this !is AstraRatingConfig.Gui.Buttons.Button.Vanilla) return null
    val material = Material.getMaterial(material.uppercase()) ?: Material.PAPER
    val itemStack = ItemStack(material)
    itemStack.editMeta { meta ->
        meta.setCustomModelData(customModelData)
    }
    return itemStack
}

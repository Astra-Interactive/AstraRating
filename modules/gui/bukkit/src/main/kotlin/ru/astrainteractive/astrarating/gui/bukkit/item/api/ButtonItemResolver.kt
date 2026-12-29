package ru.astrainteractive.astrarating.gui.bukkit.item.api

import org.bukkit.inventory.ItemStack
import ru.astrainteractive.astrarating.core.settings.model.AstraRatingConfig

internal interface ButtonItemResolver {
    fun resolve(button: AstraRatingConfig.Gui.Buttons.Button): ItemStack
}

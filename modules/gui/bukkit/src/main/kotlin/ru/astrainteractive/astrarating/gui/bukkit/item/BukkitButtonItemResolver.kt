package ru.astrainteractive.astrarating.gui.bukkit.item

import org.bukkit.Material
import org.bukkit.inventory.ItemStack
import ru.astrainteractive.astrarating.core.settings.model.AstraRatingConfig
import ru.astrainteractive.astrarating.gui.bukkit.item.api.ButtonItemResolver
import ru.astrainteractive.astrarating.gui.bukkit.item.api.CustomItemPluginAvailability
import ru.astrainteractive.astrarating.gui.bukkit.item.api.CustomItemResolver
import ru.astrainteractive.astrarating.gui.bukkit.util.toVanillaItemStack
import ru.astrainteractive.klibs.mikro.core.logging.JUtiltLogger
import ru.astrainteractive.klibs.mikro.core.logging.Logger

internal class BukkitButtonItemResolver(
    private val availability: CustomItemPluginAvailability,
    private val itemsAdderFactory: CustomItemResolver.Factory
) : ButtonItemResolver,
    Logger by JUtiltLogger("AstraRating-ButtonItemResolver").withoutParentHandlers() {
    private val itemsAdderResolver: CustomItemResolver by lazy(itemsAdderFactory::build)

    override fun resolve(button: AstraRatingConfig.Gui.Buttons.Button): ItemStack {
        return when (button) {
            is AstraRatingConfig.Gui.Buttons.Button.Vanilla -> button.toVanillaItemStack() ?: ItemStack(Material.PAPER)
            is AstraRatingConfig.Gui.Buttons.Button.ItemsAdder -> {
                val customItem = if (availability.isAvailable()) {
                    itemsAdderResolver.findItemStack(button.namespaceId)
                } else {
                    null
                }
                customItem ?: run {
                    warn { "ItemsAdder item '${button.namespaceId.value}' is unavailable, falling back to PAPER" }
                    ItemStack(Material.PAPER)
                }
            }
        }
    }
}

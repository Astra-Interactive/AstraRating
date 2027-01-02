package ru.astrainteractive.astrarating.gui.bukkit.item.di

import ru.astrainteractive.astralibs.server.plugin.PluginStatusProvider
import ru.astrainteractive.astrarating.gui.bukkit.item.BukkitButtonItemResolver
import ru.astrainteractive.astrarating.gui.bukkit.item.ItemsAdderCustomItemResolver
import ru.astrainteractive.astrarating.gui.bukkit.item.api.ButtonItemResolver
import ru.astrainteractive.astrarating.gui.bukkit.item.api.CustomItemPluginAvailability
import ru.astrainteractive.astrarating.gui.bukkit.item.api.CustomItemResolver

internal class BukkitItemModule(
    pluginStatusProvider: PluginStatusProvider
) {
    val buttonItemResolver: ButtonItemResolver = BukkitButtonItemResolver(
        availability = CustomItemPluginAvailability {
            pluginStatusProvider.isPluginEnabled("ItemsAdder")
        },
        itemsAdderFactory = CustomItemResolver.Factory(::ItemsAdderCustomItemResolver)
    )
}

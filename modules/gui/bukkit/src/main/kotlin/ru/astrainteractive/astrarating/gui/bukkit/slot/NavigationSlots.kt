@file:Suppress("ExpressionBodyOnOneLine")

package ru.astrainteractive.astrarating.gui.bukkit.slot

import ru.astrainteractive.astralibs.menu.clicker.Click
import ru.astrainteractive.astralibs.menu.slot.InventorySlot
import ru.astrainteractive.astralibs.menu.slot.editMeta
import ru.astrainteractive.astralibs.menu.slot.setIndex
import ru.astrainteractive.astralibs.menu.slot.setItemStack
import ru.astrainteractive.astralibs.menu.slot.setOnClickListener
import ru.astrainteractive.astrarating.gui.bukkit.context.SlotContext

internal fun SlotContext.backPageSlot(index: Int, click: Click) = InventorySlot.Builder()
    .setIndex(index = index)
    .setItemStack(buttonItemResolver.resolve(config.gui.buttons.back))
    .editMeta { displayName(translation.menu.close.toComponent(locale)) }
    .setOnClickListener(click)
    .build()

internal fun SlotContext.nextPageSlot(index: Int, click: Click): InventorySlot = InventorySlot.Builder()
    .setIndex(index = index)
    .setItemStack(buttonItemResolver.resolve(config.gui.buttons.next))
    .editMeta { displayName(translation.menu.nextPage.toComponent(locale)) }
    .setOnClickListener(click)
    .build()

internal fun SlotContext.prevPageSlot(index: Int, click: Click): InventorySlot = InventorySlot.Builder()
    .setIndex(index = index)
    .setItemStack(buttonItemResolver.resolve(config.gui.buttons.prev))
    .editMeta { displayName(translation.menu.previousPage.toComponent(locale)) }
    .setOnClickListener(click)
    .build()

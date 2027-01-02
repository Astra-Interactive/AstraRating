@file:Suppress("FieldDependencyConstruction", "TrivialLambdaReference")

package ru.astrainteractive.astrarating.gui.bukkit.rating.ranking.gui

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.kyori.adventure.text.Component
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryOpenEvent
import org.bukkit.inventory.meta.SkullMeta
import ru.astrainteractive.astralibs.coroutines.withTimings
import ru.astrainteractive.astralibs.menu.clicker.Click
import ru.astrainteractive.astralibs.menu.core.clear
import ru.astrainteractive.astralibs.menu.core.setInventorySlot
import ru.astrainteractive.astralibs.menu.holder.DefaultPlayerHolder
import ru.astrainteractive.astralibs.menu.inventory.api.InventoryMenu
import ru.astrainteractive.astralibs.menu.inventory.model.InventorySize
import ru.astrainteractive.astralibs.menu.layout.mapSlotsNotNullIndexed
import ru.astrainteractive.astralibs.menu.paginator.api.DefaultPaginator
import ru.astrainteractive.astralibs.menu.paginator.api.context
import ru.astrainteractive.astralibs.menu.paginator.api.openNextPage
import ru.astrainteractive.astralibs.menu.paginator.api.openPrevPage
import ru.astrainteractive.astralibs.menu.paginator.api.setMaxItems
import ru.astrainteractive.astralibs.menu.paginator.model.indexOfSlot
import ru.astrainteractive.astralibs.menu.paginator.model.isFirstPage
import ru.astrainteractive.astralibs.menu.paginator.model.isLastPage
import ru.astrainteractive.astralibs.menu.slot.InventorySlot
import ru.astrainteractive.astralibs.server.util.asOnlineMinecraftPlayer
import ru.astrainteractive.astralibs.skin.api.SkinSource
import ru.astrainteractive.astralibs.skin.model.SkinOwner
import ru.astrainteractive.astralibs.skin.util.applySkin
import ru.astrainteractive.astrarating.core.settings.model.AstraRatingConfig
import ru.astrainteractive.astrarating.core.settings.model.AstraRatingTranslation
import ru.astrainteractive.astrarating.gui.api.rating.ranking.component.RatingPlayersComponent
import ru.astrainteractive.astrarating.gui.api.router.api.GuiRouter
import ru.astrainteractive.astrarating.gui.bukkit.context.SlotContext
import ru.astrainteractive.astrarating.gui.bukkit.item.api.ButtonItemResolver
import ru.astrainteractive.astrarating.gui.bukkit.model.RatingSlotKey
import ru.astrainteractive.astrarating.gui.bukkit.slot.GuiLoadingIndicator
import ru.astrainteractive.astrarating.gui.bukkit.slot.backPageSlot
import ru.astrainteractive.astrarating.gui.bukkit.slot.nextPageSlot
import ru.astrainteractive.astrarating.gui.bukkit.slot.playerRatingsSortSlot
import ru.astrainteractive.astrarating.gui.bukkit.slot.prevPageSlot
import ru.astrainteractive.astrarating.gui.bukkit.slot.ratingsSlot
import ru.astrainteractive.astrarating.gui.bukkit.util.ratingInventoryLayout
import ru.astrainteractive.astrarating.gui.bukkit.util.toSkinOwner
import ru.astrainteractive.klibs.kstorage.api.CachedKrate
import ru.astrainteractive.klibs.mikro.core.coroutines.CoroutineFeature
import ru.astrainteractive.klibs.mikro.core.dispatchers.KotlinDispatchers

@Suppress("LongParameterList")
internal class RatingsGUI(
    player: Player,
    private val dispatchers: KotlinDispatchers,
    translationKrate: CachedKrate<AstraRatingTranslation>,
    configKrate: CachedKrate<AstraRatingConfig>,
    buttonItemResolver: ButtonItemResolver,
    private val ratingPlayersComponent: RatingPlayersComponent,
    private val router: GuiRouter,
    private val skinSource: SkinSource
) : InventoryMenu() {

    override val childComponents: List<CoroutineScope>
        get() = listOf(ratingPlayersComponent)

    override val menuScope = CoroutineFeature.Default(dispatchers.Main).withTimings()

    private val locale = player.locale()

    private val guiLoadingIndicator = GuiLoadingIndicator(
        menu = this,
        translation = translationKrate.getValue(),
        locale = locale
    )

    private val slotContext = SlotContext(
        translationKrate = translationKrate,
        configKrate = configKrate,
        buttonItemResolver = buttonItemResolver,
        menu = this,
        locale = locale
    )

    private val inventoryMap by lazy { ratingInventoryLayout() }

    private val playerHolder = DefaultPlayerHolder(player)

    override var title: Component = translationKrate.getValue().ratingsMenu.title.toComponent(locale)

    override val inventorySize: InventorySize = InventorySize.XL

    private val paginator = DefaultPaginator(maxItemsPerPage = inventoryMap.count(RatingSlotKey.RATING_ITEM))
    private var skinLoadJob: Job? = null

    private val backPageButton: InventorySlot
        get() = slotContext.backPageSlot(
            index = inventoryMap.firstIndexOf(RatingSlotKey.BACK),
            click = { playerHolder.player.closeInventory() }
        )

    private val nextPageButton: InventorySlot
        get() = slotContext.nextPageSlot(
            index = inventoryMap.firstIndexOf(RatingSlotKey.NEXT_PAGE),
            click = { paginator.openNextPage() }
        )

    private val prevPageButton: InventorySlot
        get() = slotContext.prevPageSlot(
            index = inventoryMap.firstIndexOf(RatingSlotKey.PREV_PAGE),
            click = { paginator.openPrevPage() }
        )

    private val sortButton: InventorySlot
        get() = slotContext.playerRatingsSortSlot(
            index = inventoryMap.firstIndexOf(RatingSlotKey.SORT),
            sortType = ratingPlayersComponent.model.value.sort,
            click = { ratingPlayersComponent.onSortClicked() }
        )

    override fun onInventoryClickEvent(e: InventoryClickEvent) {
        super.onInventoryClickEvent(e)
        e.isCancelled = true
    }

    private fun setManageButtons() {
        if (!paginator.context.isFirstPage) setInventorySlot(prevPageButton)
        if (!paginator.context.isLastPage) setInventorySlot(nextPageButton)
        setInventorySlot(backPageButton)
    }

    private fun loadSkins(headSlots: Map<Int, SkinOwner>) {
        skinLoadJob?.cancel()
        if (headSlots.isEmpty()) return
        skinLoadJob = menuScope.launch {
            headSlots.forEach { (slotIndex, owner) ->
                launch(dispatchers.IO) {
                    val skin = skinSource.loadSkin(owner).getOrNull() ?: return@launch
                    withContext(dispatchers.Main) {
                        val item = inventory.getItem(slotIndex) ?: return@withContext
                        if (item.type != Material.PLAYER_HEAD) return@withContext
                        item.editMeta(SkullMeta::class.java) { meta ->
                            meta.applySkin(owner.uuid, skin)
                        }
                        inventory.setItem(slotIndex, item)
                    }
                }
            }
        }
    }

    private fun renderItemSlots() {
        val model = ratingPlayersComponent.model.value
        val headSlots = mutableMapOf<Int, SkinOwner>()
        val slots = inventoryMap.mapSlotsNotNullIndexed(RatingSlotKey.RATING_ITEM) { itemIndex, slotIndex ->
            val index = paginator.context.indexOfSlot(itemIndex)
            val userAndRating = model.userRatings.getOrNull(index) ?: return@mapSlotsNotNullIndexed null
            val owner = userAndRating.user.toSkinOwner()
            val offlinePlayer = Bukkit.getOfflinePlayer(owner.uuid)
            val playerName = offlinePlayer.name ?: owner.name
            headSlots[slotIndex] = owner
            slotContext.ratingsSlot(
                index = slotIndex,
                player = offlinePlayer,
                ratingTotal = userAndRating.ratingTotal,
                ratingCounts = userAndRating.ratingCounts,
                playerName = playerName,
                skin = null,
                click = Click {
                    val route = GuiRouter.Route.PlayerRating(
                        inventoryOwner = playerHolder.player.asOnlineMinecraftPlayer(),
                        selectedPlayerName = userAndRating.user.minecraftName,
                        selectedPlayerUUID = owner.uuid
                    )
                    router.navigate(route)
                }
            )
        }
        setInventorySlot(slots)
        loadSkins(headSlots)
    }

    override fun render() {
        super.render()
        setManageButtons()
        setInventorySlot(sortButton)
        renderItemSlots()
    }

    override fun onInventoryOpenEvent(e: InventoryOpenEvent) {
        ratingPlayersComponent.model
            .onEach { model ->
                paginator.setMaxItems(model.userRatings.size)
                if (model.isLoading) {
                    clear()
                    setManageButtons()
                    skinLoadJob?.cancel()
                    guiLoadingIndicator.display(menuScope)
                    return@onEach
                }
                guiLoadingIndicator.stop()
                render()
            }
            .flowOn(dispatchers.Main)
            .launchIn(menuScope)

        paginator.paginatorContextStateFlow
            .drop(1)
            .onEach { withContext(dispatchers.Main) { render() } }
            .launchIn(menuScope)
    }
}

@file:Suppress("FieldDependencyConstruction", "TrivialLambdaReference")

package ru.astrainteractive.astrarating.gui.bukkit.rating.player.gui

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
import org.bukkit.OfflinePlayer
import org.bukkit.entity.Player
import org.bukkit.event.inventory.ClickType
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryOpenEvent
import org.bukkit.inventory.meta.SkullMeta
import ru.astrainteractive.astralibs.coroutines.withTimings
import ru.astrainteractive.astralibs.menu.clicker.Click
import ru.astrainteractive.astralibs.menu.core.clear
import ru.astrainteractive.astralibs.menu.core.setInventorySlot
import ru.astrainteractive.astralibs.menu.holder.DefaultPlayerHolder
import ru.astrainteractive.astralibs.menu.holder.PlayerHolder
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
import ru.astrainteractive.astralibs.server.permission.asKPermissible
import ru.astrainteractive.astralibs.server.util.asOnlineMinecraftPlayer
import ru.astrainteractive.astralibs.skin.api.SkinSource
import ru.astrainteractive.astralibs.skin.model.SkinOwner
import ru.astrainteractive.astralibs.skin.util.applySkin
import ru.astrainteractive.astrarating.core.settings.model.AstraRatingConfig
import ru.astrainteractive.astrarating.core.settings.model.AstraRatingPermission
import ru.astrainteractive.astrarating.core.settings.model.AstraRatingTranslation
import ru.astrainteractive.astrarating.gui.api.rating.player.component.RatingPlayerComponent
import ru.astrainteractive.astrarating.gui.api.router.api.GuiRouter
import ru.astrainteractive.astrarating.gui.bukkit.context.SlotContext
import ru.astrainteractive.astrarating.gui.bukkit.item.api.ButtonItemResolver
import ru.astrainteractive.astrarating.gui.bukkit.model.RatingSlotKey
import ru.astrainteractive.astrarating.gui.bukkit.slot.GuiLoadingIndicator
import ru.astrainteractive.astrarating.gui.bukkit.slot.backPageSlot
import ru.astrainteractive.astrarating.gui.bukkit.slot.killEventSlot
import ru.astrainteractive.astrarating.gui.bukkit.slot.nextPageSlot
import ru.astrainteractive.astrarating.gui.bukkit.slot.playerRatingsSlot
import ru.astrainteractive.astrarating.gui.bukkit.slot.prevPageSlot
import ru.astrainteractive.astrarating.gui.bukkit.slot.ratingsSortSlot
import ru.astrainteractive.astrarating.gui.bukkit.util.ratingInventoryLayout
import ru.astrainteractive.astrarating.gui.bukkit.util.toSkinOwner
import ru.astrainteractive.klibs.kstorage.api.CachedKrate
import ru.astrainteractive.klibs.kstorage.api.getValue
import ru.astrainteractive.klibs.mikro.core.coroutines.CoroutineFeature
import ru.astrainteractive.klibs.mikro.core.dispatchers.KotlinDispatchers
import java.util.UUID

@Suppress("LongParameterList")
internal class PlayerRatingsGUI(
    selectedPlayerName: String,
    private val player: Player,
    private val ratingPlayerComponent: RatingPlayerComponent,
    private val router: GuiRouter,
    private val translationKrate: CachedKrate<AstraRatingTranslation>,
    configKrate: CachedKrate<AstraRatingConfig>,
    buttonItemResolver: ButtonItemResolver,
    private val dispatchers: KotlinDispatchers,
    private val skinSource: SkinSource
) : InventoryMenu() {
    override val childComponents: List<CoroutineScope>
        get() = listOf(ratingPlayerComponent)

    override val menuScope = CoroutineFeature.Default(dispatchers.Main).withTimings()

    private val translation by translationKrate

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

    private val playerHolder: PlayerHolder = DefaultPlayerHolder(player)

    override var title: Component = translation.playerRatingsMenu.title(selectedPlayerName).toComponent(locale)

    override val inventorySize: InventorySize = InventorySize.XL

    private val paginator = DefaultPaginator(maxItemsPerPage = inventoryMap.count(RatingSlotKey.RATING_ITEM))
    private var skinLoadJob: Job? = null

    private val backPageButton: InventorySlot
        get() = slotContext.backPageSlot(
            index = inventoryMap.firstIndexOf(RatingSlotKey.BACK),
            click = {
                val route = GuiRouter.Route.AllRatings(player.asOnlineMinecraftPlayer())
                router.navigate(route)
            }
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
        get() = slotContext.ratingsSortSlot(
            index = inventoryMap.firstIndexOf(RatingSlotKey.SORT),
            sortType = ratingPlayerComponent.model.value.sort,
            click = { ratingPlayerComponent.onSortClicked() }
        )

    private val killEventSlot: InventorySlot?
        get() = slotContext.killEventSlot(
            index = inventoryMap.firstIndexOf(RatingSlotKey.EVENT),
            killCounts = ratingPlayerComponent.model.value.killCounts
        )

    private val canDelete: Boolean
        get() = playerHolder.player
            .asKPermissible()
            .hasPermission(AstraRatingPermission.DeleteReport)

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
        val ratings = ratingPlayerComponent.model.value.userRatings
        val headSlots = mutableMapOf<Int, SkinOwner>()
        val reportedPlayers = HashMap<String, OfflinePlayer>()
        val slots = inventoryMap.mapSlotsNotNullIndexed(RatingSlotKey.RATING_ITEM) { itemIndex, slotIndex ->
            val index = paginator.context.indexOfSlot(itemIndex)
            val userAndRating = ratings.getOrNull(index) ?: return@mapSlotsNotNullIndexed null
            val owner = userAndRating.userCreatedReport?.toSkinOwner()
            if (owner != null) headSlots[slotIndex] = owner
            val reporterOfflinePlayer = owner?.let { skinOwner -> Bukkit.getOfflinePlayer(skinOwner.uuid) }
            val reporterName = reporterOfflinePlayer?.name ?: owner?.name ?: "-"
            val ratedPlayer = reportedPlayers.getOrPut(userAndRating.reportedUser.minecraftUUID) {
                Bukkit.getOfflinePlayer(UUID.fromString(userAndRating.reportedUser.minecraftUUID))
            }
            slotContext.playerRatingsSlot(
                index = slotIndex,
                userCreatedReportName = reporterName,
                userCreatedReportPlayer = reporterOfflinePlayer,
                isPositive = userAndRating.rating > 0,
                message = userAndRating.message,
                ratedPlayer = ratedPlayer,
                canDelete = canDelete,
                skin = null,
                click = Click { clickEvent ->
                    if (!canDelete) return@Click
                    if (clickEvent.click != ClickType.LEFT) return@Click
                    val item = ratings
                        .getOrNull(paginator.context.maxItemsPerPage * paginator.context.page + clickEvent.slot)
                        ?: return@Click
                    ratingPlayerComponent.onDeleteClicked(item)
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
        killEventSlot?.let { slot -> setInventorySlot(slot) }
        renderItemSlots()
    }

    override fun onInventoryOpenEvent(e: InventoryOpenEvent) {
        ratingPlayerComponent.model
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

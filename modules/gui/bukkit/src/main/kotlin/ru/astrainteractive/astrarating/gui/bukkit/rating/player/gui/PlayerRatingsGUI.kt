@file:Suppress("FieldDependencyConstruction", "TrivialLambdaReference")

package ru.astrainteractive.astrarating.gui.bukkit.rating.player.gui

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.withContext
import net.kyori.adventure.text.Component
import org.bukkit.entity.Player
import org.bukkit.event.inventory.ClickType
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryOpenEvent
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
import ru.astrainteractive.astralibs.skin.model.PlayerSkin
import ru.astrainteractive.astralibs.skin.model.SkinOwner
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
import ru.astrainteractive.astrarating.gui.bukkit.util.normalName
import ru.astrainteractive.astrarating.gui.bukkit.util.offlinePlayer
import ru.astrainteractive.astrarating.gui.bukkit.util.ratingInventoryLayout
import ru.astrainteractive.astrarating.gui.bukkit.util.skinsFlow
import ru.astrainteractive.astrarating.gui.bukkit.util.toSkinOwner
import ru.astrainteractive.klibs.kstorage.api.CachedKrate
import ru.astrainteractive.klibs.kstorage.api.getValue
import ru.astrainteractive.klibs.mikro.core.coroutines.CoroutineFeature
import ru.astrainteractive.klibs.mikro.core.dispatchers.KotlinDispatchers
import kotlin.time.Duration.Companion.milliseconds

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

    private val visibleSkinOwners: Flow<List<SkinOwner>>
        get() = combine(
            ratingPlayerComponent.model,
            paginator.paginatorContextStateFlow
        ) { model, paginatorContext ->
            model.userRatings
                .drop(paginatorContext.indexOfSlot(0))
                .take(paginatorContext.maxItemsPerPage)
                .mapNotNull { userRating -> userRating.userCreatedReport?.toSkinOwner() }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val skins: SharedFlow<Map<SkinOwner, PlayerSkin>> by lazy {
        visibleSkinOwners
            .distinctUntilChanged()
            .flatMapLatest { owners -> skinSource.skinsFlow(owners) }
            .filter { loaded -> loaded.isNotEmpty() }
            .flowOn(dispatchers.IO)
            .conflate()
            .shareIn(
                scope = menuScope,
                started = SharingStarted.Eagerly,
                replay = 1
            )
    }

    private val loadedSkins: Map<SkinOwner, PlayerSkin>
        get() = skins.replayCache.firstOrNull().orEmpty()

    private val itemSlots: List<InventorySlot>
        get() {
            val ratings = ratingPlayerComponent.model.value.userRatings
            return inventoryMap.mapSlotsNotNullIndexed(RatingSlotKey.RATING_ITEM) { itemIndex, slotIndex ->
                val index = paginator.context.indexOfSlot(itemIndex)
                val userAndRating = ratings.getOrNull(index) ?: return@mapSlotsNotNullIndexed null
                slotContext.playerRatingsSlot(
                    index = slotIndex,
                    userCreatedReportName = userAndRating.userCreatedReport?.normalName ?: "-",
                    userCreatedReportPlayer = userAndRating.userCreatedReport?.offlinePlayer,
                    isPositive = userAndRating.rating > 0,
                    message = userAndRating.message,
                    ratedPlayer = userAndRating.reportedUser.offlinePlayer,
                    canDelete = canDelete,
                    skin = userAndRating.userCreatedReport?.let { user -> loadedSkins[user.toSkinOwner()] },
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
        }

    override fun onInventoryClickEvent(e: InventoryClickEvent) {
        super.onInventoryClickEvent(e)
        e.isCancelled = true
    }

    private fun setManageButtons() {
        if (!paginator.context.isFirstPage) setInventorySlot(prevPageButton)
        if (!paginator.context.isLastPage) setInventorySlot(nextPageButton)
        setInventorySlot(backPageButton)
    }

    override fun render() {
        super.render()
        setManageButtons()
        setInventorySlot(sortButton)
        killEventSlot?.let { slot -> setInventorySlot(slot) }
        setInventorySlot(itemSlots)
    }

    override fun onInventoryOpenEvent(e: InventoryOpenEvent) {
        ratingPlayerComponent.model
            .onEach { model ->
                paginator.setMaxItems(model.userRatings.size)
                if (model.isLoading) {
                    clear()
                    setManageButtons()
                    guiLoadingIndicator.display(menuScope)
                } else {
                    guiLoadingIndicator.stop()
                    render()
                }
            }
            .flowOn(dispatchers.Main)
            .launchIn(menuScope)

        paginator.paginatorContextStateFlow
            .drop(1)
            .onEach { withContext(dispatchers.Main) { render() } }
            .launchIn(menuScope)

        skins
            .filter { !ratingPlayerComponent.model.value.isLoading }
            .onEach {
                render()
                delay(250.milliseconds)
            }
            .launchIn(menuScope)
    }
}

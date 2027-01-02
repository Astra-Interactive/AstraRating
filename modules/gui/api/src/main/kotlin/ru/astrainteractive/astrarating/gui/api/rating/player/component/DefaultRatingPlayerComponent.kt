package ru.astrainteractive.astrarating.gui.api.rating.player.component

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.astrainteractive.astralibs.coroutines.withTimings
import ru.astrainteractive.astralibs.skin.api.SkinSource
import ru.astrainteractive.astralibs.skin.model.SkinOwner
import ru.astrainteractive.astrarating.data.dao.rating.api.RatingRepository
import ru.astrainteractive.astrarating.data.dao.rating.model.UserRating
import ru.astrainteractive.astrarating.gui.api.model.LoadedSkin
import ru.astrainteractive.astrarating.gui.api.rating.player.model.UserRatingWithSkin
import ru.astrainteractive.astrarating.gui.api.rating.player.model.UserRatingsSort
import ru.astrainteractive.astrarating.gui.api.rating.player.util.sortedBy
import ru.astrainteractive.astrarating.gui.api.rating.player.util.sortedWithSkinsBy
import ru.astrainteractive.astrarating.gui.api.util.nextAfter
import ru.astrainteractive.astrarating.gui.api.util.toSkinOwner
import ru.astrainteractive.klibs.mikro.core.coroutines.CoroutineFeature
import ru.astrainteractive.klibs.mikro.core.dispatchers.KotlinDispatchers
import ru.astrainteractive.klibs.mikro.core.logging.JUtiltLogger
import ru.astrainteractive.klibs.mikro.core.logging.Logger
import java.util.UUID

internal class DefaultRatingPlayerComponent(
    playerName: String,
    playerUUID: UUID,
    private val ratingRepository: RatingRepository,
    private val dispatchers: KotlinDispatchers,
    private val skinSource: SkinSource
) : RatingPlayerComponent,
    CoroutineFeature by CoroutineFeature.Default(dispatchers.Main).withTimings(),
    Logger by JUtiltLogger("AstraRating-RatingPlayerComponent") {
    private val internalModel = MutableStateFlow(
        RatingPlayerComponent.Model(
            playerName = playerName,
            playerUUID = playerUUID,
            allRatings = emptyList(),
            sort = UserRatingsSort.Rating(false),
            isLoading = false
        )
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    override val model: StateFlow<RatingPlayerComponent.Model> = internalModel
        .flatMapLatest { modelValue ->
            channelFlow {
                modelValue.allRatings
                    .mapNotNull { item -> item.rating.userCreatedReport?.toSkinOwner() }
                    .distinctBy(SkinOwner::uuid)
                    .forEach { owner ->
                        launch(dispatchers.IO) {
                            val skin = skinSource.loadSkin(owner).getOrNull() ?: return@launch
                            send(LoadedSkin(uuid = owner.uuid.toString(), skin = skin))
                        }
                    }
            }.runningFold(modelValue) { state, loaded ->
                state.copy(
                    allRatings = state.allRatings.map { item ->
                        if (item.rating.userCreatedReport?.minecraftUUID == loaded.uuid) {
                            item.copy(skin = loaded.skin)
                        } else {
                            item
                        }
                    }
                )
            }
        }
        .stateIn(
            scope = this,
            started = SharingStarted.Eagerly,
            initialValue = internalModel.value
        )

    override fun onSortClicked(isRightClick: Boolean) {
        launch(dispatchers.IO) {
            val newSort = SORTS.nextAfter(internalModel.value.sort, backwards = isRightClick)
            internalModel.update { currentModel ->
                currentModel.copy(
                    sort = newSort,
                    allRatings = currentModel.allRatings.sortedWithSkinsBy(newSort)
                )
            }
        }
    }

    private fun reload() {
        launch(dispatchers.IO) {
            internalModel.update { currentModel -> currentModel.copy(isLoading = true) }
            val userRatings = ratingRepository.fetchUserRatings(internalModel.value.playerUUID)
                .onFailure { t -> error(t) { "#reload ratings of ${internalModel.value.playerName} failed" } }
                .getOrDefault(emptyList())
            internalModel.update { currentModel ->
                currentModel.copy(
                    allRatings = userRatings
                        .sortedBy(currentModel.sort)
                        .map { rating -> UserRatingWithSkin(rating = rating, skin = null) },
                    isLoading = false
                )
            }
        }
    }

    override fun onDeleteClicked(item: UserRating) {
        launch(dispatchers.IO) {
            internalModel.update { currentModel -> currentModel.copy(isLoading = true) }
            ratingRepository.deleteUserRating(item)
                .onFailure { t -> error(t) { "#onDeleteClicked rating ${item.id} failed" } }
            internalModel.update { currentModel -> currentModel.copy(isLoading = false) }
            reload()
        }
    }

    init {
        reload()
    }

    companion object {
        private val SORTS = listOf(
            UserRatingsSort.Rating(true),
            UserRatingsSort.Rating(false),
            UserRatingsSort.Player(true),
            UserRatingsSort.Player(false),
            UserRatingsSort.Date(true),
            UserRatingsSort.Date(false)
        )
    }
}

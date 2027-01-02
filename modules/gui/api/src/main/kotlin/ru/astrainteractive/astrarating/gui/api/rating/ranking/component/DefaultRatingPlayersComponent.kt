package ru.astrainteractive.astrarating.gui.api.rating.ranking.component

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
import ru.astrainteractive.astrarating.data.dao.rating.api.RatedUsersCache
import ru.astrainteractive.astrarating.data.dao.rating.model.RatedUser
import ru.astrainteractive.astrarating.gui.api.model.LoadedSkin
import ru.astrainteractive.astrarating.gui.api.rating.ranking.model.RatedUserWithSkin
import ru.astrainteractive.astrarating.gui.api.rating.ranking.model.UsersRatingsSort
import ru.astrainteractive.astrarating.gui.api.util.nextAfter
import ru.astrainteractive.astrarating.gui.api.util.sortedBy
import ru.astrainteractive.astrarating.gui.api.util.toSkinOwner
import ru.astrainteractive.klibs.mikro.core.coroutines.CoroutineFeature
import ru.astrainteractive.klibs.mikro.core.dispatchers.KotlinDispatchers

internal class DefaultRatingPlayersComponent(
    private val ratedUsersCache: RatedUsersCache,
    dispatchers: KotlinDispatchers,
    private val skinSource: SkinSource
) : RatingPlayersComponent,
    CoroutineFeature by CoroutineFeature.Default(dispatchers.Main).withTimings() {
    private val internalModel = MutableStateFlow(
        RatingPlayersComponent.Model(
            userRatings = emptyList(),
            sort = UsersRatingsSort.TotalRating(false),
            isLoading = false
        )
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    override val model: StateFlow<RatingPlayersComponent.Model> = internalModel
        .flatMapLatest { modelValue ->
            channelFlow {
                modelValue.userRatings
                    .mapNotNull { ratedUser -> ratedUser.user.toSkinOwner() }
                    .distinctBy(SkinOwner::uuid)
                    .forEach { owner ->
                        launch(dispatchers.IO) {
                            val skin = skinSource.loadSkin(owner).getOrNull() ?: return@launch
                            send(LoadedSkin(uuid = owner.uuid.toString(), skin = skin))
                        }
                    }
            }.runningFold(modelValue) { state, loaded ->
                state.copy(
                    userRatings = state.userRatings.map { item ->
                        if (item.user.minecraftUUID == loaded.uuid) item.copy(skin = loaded.skin) else item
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
        val newSort = SORTS.nextAfter(internalModel.value.sort, backwards = isRightClick)
        internalModel.update { currentModel ->
            currentModel.copy(
                userRatings = currentModel.userRatings.sortedBy(newSort.isAsc, RatedUserWithSkin::ratingTotal),
                sort = newSort
            )
        }
    }

    init {
        launch(dispatchers.IO) {
            internalModel.update { currentModel -> currentModel.copy(isLoading = true) }
            val userRatings = ratedUsersCache.fetchUsersTotalRating()
            internalModel.update { currentModel ->
                currentModel.copy(
                    userRatings = userRatings
                        .sortedBy(currentModel.sort.isAsc, RatedUser::ratingTotal)
                        .map { ratedUser ->
                            RatedUserWithSkin(
                                user = ratedUser.user,
                                ratingTotal = ratedUser.ratingTotal,
                                ratingCounts = ratedUser.ratingCounts,
                                skin = null
                            )
                        },
                    isLoading = false
                )
            }
        }
    }

    companion object {
        private val SORTS = listOf(UsersRatingsSort.TotalRating(true), UsersRatingsSort.TotalRating(false))
    }
}

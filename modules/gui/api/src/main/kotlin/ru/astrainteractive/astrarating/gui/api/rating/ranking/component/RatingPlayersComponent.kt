package ru.astrainteractive.astrarating.gui.api.rating.ranking.component

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import ru.astrainteractive.astrarating.gui.api.rating.ranking.model.RatedUserWithSkin
import ru.astrainteractive.astrarating.gui.api.rating.ranking.model.UsersRatingsSort

interface RatingPlayersComponent : CoroutineScope {
    val model: StateFlow<Model>

    fun onSortClicked(isRightClick: Boolean = false)

    data class Model(
        val userRatings: List<RatedUserWithSkin>,
        val sort: UsersRatingsSort,
        val isLoading: Boolean
    )
}

@file:Suppress("MaximumLineLength", "MaxLineLength", "LongParameterList", "DataClassContainsFunctions")

package ru.astrainteractive.astrarating.core.settings.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import ru.astrainteractive.astralibs.command.api.exception.CommandErrorMessages
import ru.astrainteractive.astralibs.command.api.reload.ReloadMessages
import ru.astrainteractive.astralibs.localization.component.LocalizableComponent
import ru.astrainteractive.astralibs.localization.component.replace
import ru.astrainteractive.astralibs.localization.locale.MinecraftLocales
import ru.astrainteractive.astralibs.localization.text.LocalizedText

@Serializable
data class AstraRatingTranslation(
    @SerialName("command_error")
    val commandError: CommandError = CommandError(),
    @SerialName("reload")
    val reload: Reload = Reload(),
    @SerialName("rating_change")
    val ratingChange: RatingChange = RatingChange(),
    @SerialName("player_kill")
    val playerKill: PlayerKill = PlayerKill(),
    @SerialName("menu")
    val menu: Menu = Menu(),
    @SerialName("ratings_menu")
    val ratingsMenu: RatingsMenu = RatingsMenu(),
    @SerialName("player_ratings_menu")
    val playerRatingsMenu: PlayerRatingsMenu = PlayerRatingsMenu(),
    @SerialName("sort")
    val sort: Sort = Sort()
) {
    @Serializable
    data class CommandError(
        @SerialName("unknown_error")
        override val unknownError: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "&4Неизвестная ошибка")
            translation(MinecraftLocales.EN_US, "&4Unknown error")
        },
        @SerialName("wrong_usage")
        override val wrongUsage: LocalizedText = PREFIX.concat(
            LocalizedText.build {
                translation(MinecraftLocales.RU_RU, "&3Команда введена неверно")
                translation(MinecraftLocales.EN_US, "&3Wrong command usage")
            }
        ),
        @SerialName("no_permission")
        override val noPermission: LocalizedText = PREFIX.concat(
            LocalizedText.build {
                translation(MinecraftLocales.RU_RU, "&4У вас нет прав!")
                translation(MinecraftLocales.EN_US, "&4You don't have permission!")
            }
        ),
        @SerialName("players_only")
        override val playersOnly: LocalizedText = PREFIX.concat(
            LocalizedText.build {
                translation(MinecraftLocales.RU_RU, "&4Эта команда только для игроков!")
                translation(MinecraftLocales.EN_US, "&4Only players can use this command!")
            }
        ),
        @SerialName("player_not_found")
        override val playerNotFound: LocalizedText = PREFIX.concat(
            LocalizedText.build {
                translation(MinecraftLocales.RU_RU, "&4Такого игрока нет!")
                translation(MinecraftLocales.EN_US, "&4There is no such player!")
            }
        ),
        @SerialName("invalid_argument")
        override val invalidArgument: LocalizedText = PREFIX.concat(
            LocalizedText.build {
                translation(MinecraftLocales.RU_RU, "&4Неверное значение аргумента!")
                translation(MinecraftLocales.EN_US, "&4Invalid argument value!")
            }
        )
    ) : CommandErrorMessages

    @Serializable
    data class Reload(
        @SerialName("started")
        override val started: LocalizedText = PREFIX.concat(
            LocalizedText.build {
                translation(MinecraftLocales.RU_RU, "&3Перезагружаю плагин")
                translation(MinecraftLocales.EN_US, "&3Reloading the plugin")
            }
        ),
        @SerialName("completed")
        override val completed: LocalizedText = PREFIX.concat(
            LocalizedText.build {
                translation(MinecraftLocales.RU_RU, "&3Плагин перезагружен")
                translation(MinecraftLocales.EN_US, "&3Reload complete")
            }
        )
    ) : ReloadMessages

    @Serializable
    data class RatingChange(
        @SerialName("liked")
        private val liked: LocalizedText = PREFIX.concat(
            LocalizedText.build {
                translation(MinecraftLocales.RU_RU, "&3Вы повысили рейтинг игрока %player%")
                translation(MinecraftLocales.EN_US, "&3You raised the rating of %player%")
            }
        ),
        @SerialName("disliked")
        private val disliked: LocalizedText = PREFIX.concat(
            LocalizedText.build {
                translation(MinecraftLocales.RU_RU, "&4Вы понизили рейтинг игрока %player%")
                translation(MinecraftLocales.EN_US, "&4You lowered the rating of %player%")
            }
        ),
        @SerialName("cannot_rate_self")
        val cannotRateSelf: LocalizedText = PREFIX.concat(
            LocalizedText.build {
                translation(MinecraftLocales.RU_RU, "&4Самому себе ставить оценку нельзя!")
                translation(MinecraftLocales.EN_US, "&4You can't rate yourself!")
            }
        ),
        @SerialName("wrong_message_length")
        val wrongMessageLength: LocalizedText = PREFIX.concat(
            LocalizedText.build {
                translation(MinecraftLocales.RU_RU, "&4Причина должна быть от 5 до 30 символов")
                translation(MinecraftLocales.EN_US, "&4The reason must be 5 to 30 characters long")
            }
        ),
        @SerialName("daily_limit")
        val dailyLimit: LocalizedText = PREFIX.concat(
            LocalizedText.build {
                translation(MinecraftLocales.RU_RU, "&4На сегодня ваши голоса закончились")
                translation(MinecraftLocales.EN_US, "&4You have no votes left today")
            }
        ),
        @SerialName("player_limit")
        val playerLimit: LocalizedText = PREFIX.concat(
            LocalizedText.build {
                translation(MinecraftLocales.RU_RU, "&4За этого игрока сегодня больше голосовать нельзя")
                translation(MinecraftLocales.EN_US, "&4You can't vote for this player again today")
            }
        )
    ) {
        fun liked(playerName: String): LocalizableComponent = liked.replace("%player%", playerName)

        fun disliked(playerName: String): LocalizableComponent = disliked.replace("%player%", playerName)
    }

    @Serializable
    data class PlayerKill(
        @SerialName("rating_lowered")
        private val ratingLowered: LocalizedText = PREFIX.concat(
            LocalizedText.build {
                translation(MinecraftLocales.RU_RU, "&7Вы убили игрока %killed_player%, ваш рейтинг понизился")
                translation(MinecraftLocales.EN_US, "&7You killed %killed_player%, your rating went down")
            }
        ),
        @SerialName("reason")
        private val reason: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "&7Убийство: &2%killed_player%")
            translation(MinecraftLocales.EN_US, "&7Killed &2%killed_player%")
        }
    ) {
        fun ratingLowered(playerName: String): LocalizableComponent {
            return ratingLowered.replace("%killed_player%", playerName)
        }

        fun reason(playerName: String): LocalizableComponent = reason.replace("%killed_player%", playerName)
    }

    @Serializable
    data class Menu(
        @SerialName("loading")
        val loading: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "&7Загрузка...")
            translation(MinecraftLocales.EN_US, "&7Loading...")
        },
        @SerialName("previous_page")
        val previousPage: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "&7Пред. страница")
            translation(MinecraftLocales.EN_US, "&7Previous page")
        },
        @SerialName("next_page")
        val nextPage: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "&7След. страница")
            translation(MinecraftLocales.EN_US, "&7Next page")
        },
        @SerialName("close")
        val close: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "&7Закрыть")
            translation(MinecraftLocales.EN_US, "&7Close")
        },
        @SerialName("player_name")
        private val playerName: LocalizedText = LocalizedText.shared("&2%player%"),
        @SerialName("first_connection")
        private val firstConnection: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "&7Впервые зашёл: %time%")
            translation(MinecraftLocales.EN_US, "&7First joined: %time%")
        },
        @SerialName("last_connection")
        private val lastConnection: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "&7Был в сети: %time%")
            translation(MinecraftLocales.EN_US, "&7Last seen: %time%")
        },
        @SerialName("positive_value")
        private val positiveValue: LocalizedText = LocalizedText.shared("&2%value%"),
        @SerialName("negative_value")
        private val negativeValue: LocalizedText = LocalizedText.shared("&4%value%")
    ) {
        fun playerName(name: String): LocalizableComponent = playerName.replace("%player%", name)

        fun firstConnection(time: String): LocalizableComponent = firstConnection.replace("%time%", time)

        fun lastConnection(time: String): LocalizableComponent = lastConnection.replace("%time%", time)

        fun ratingValue(isPositive: Boolean, text: String): LocalizableComponent {
            val template = if (isPositive) positiveValue else negativeValue
            return template.replace("%value%", text)
        }
    }

    @Serializable
    data class RatingsMenu(
        @SerialName("title")
        val title: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "&2Рейтинг")
            translation(MinecraftLocales.EN_US, "&2Rating")
        },
        @SerialName("total")
        private val total: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "&7Рейтинг: %rating%")
            translation(MinecraftLocales.EN_US, "&7Rating: %rating%")
        },
        @SerialName("count")
        private val count: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "&7Оценок: %count%")
            translation(MinecraftLocales.EN_US, "&7Votes: %count%")
        }
    ) {
        fun total(rating: LocalizableComponent): LocalizableComponent = total.replace("%rating%", rating)

        fun count(ratingCount: Long): LocalizableComponent = count.replace("%count%", ratingCount.toString())
    }

    @Serializable
    data class PlayerRatingsMenu(
        @SerialName("title")
        private val title: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "&2Рейтинг игрока %player%")
            translation(MinecraftLocales.EN_US, "&2Rating of %player%")
        },
        @SerialName("message")
        private val message: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "&7Сообщение: %message%")
            translation(MinecraftLocales.EN_US, "&7Message: %message%")
        },
        @SerialName("click_to_delete")
        val clickToDelete: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "&4ЛКМ - удалить")
            translation(MinecraftLocales.EN_US, "&4Left-click to delete")
        },
        @SerialName("events_title")
        val eventsTitle: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "&7Остальное")
            translation(MinecraftLocales.EN_US, "&7Other")
        },
        @SerialName("kill_count")
        private val killCount: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "&7Убийств: &2%kills%")
            translation(MinecraftLocales.EN_US, "&7Kills: &2%kills%")
        }
    ) {
        fun title(playerName: String): LocalizableComponent = title.replace("%player%", playerName)

        fun message(text: LocalizableComponent): LocalizableComponent = message.replace("%message%", text)

        fun killCount(count: Int): LocalizableComponent = killCount.replace("%kills%", count.toString())
    }

    @Serializable
    data class Sort(
        @SerialName("title")
        val title: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "&7Сортировка")
            translation(MinecraftLocales.EN_US, "&7Sort")
        },
        @SerialName("player")
        val player: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "Игроки")
            translation(MinecraftLocales.EN_US, "Players")
        },
        @SerialName("date")
        val date: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "Дата")
            translation(MinecraftLocales.EN_US, "Date")
        },
        @SerialName("rating")
        val rating: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "Рейтинг")
            translation(MinecraftLocales.EN_US, "Rating")
        },
        @SerialName("option")
        private val option: LocalizedText = LocalizedText.shared("&f%sort%"),
        @SerialName("selected_ascending")
        private val selectedAscending: LocalizedText = LocalizedText.shared("&6%sort% &6&l↓"),
        @SerialName("selected_descending")
        private val selectedDescending: LocalizedText = LocalizedText.shared("&6%sort% &6&l↑")
    ) {
        fun option(sort: LocalizableComponent, isSelected: Boolean, isAscending: Boolean): LocalizableComponent {
            val template = when {
                !isSelected -> option
                isAscending -> selectedAscending
                else -> selectedDescending
            }
            return template.replace("%sort%", sort)
        }
    }

    companion object {
        private val PREFIX = LocalizedText.shared("&6[AR] ")
    }
}

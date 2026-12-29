package ru.astrainteractive.astrarating.core.settings.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AstraRatingConfig(
    // Maximum rating player can give players in total
    // Can be overwritten in LuckPerms
    @SerialName("max_rating_per_day")
    val maxRatingPerDay: Int = 5,
    // Maximum rating player can give another player per day
    // Can be overwritten in LuckPerms
    @SerialName("max_rating_per_player")
    val maxRatingPerPlayer: Int = 1,
    // Check if player, which creates report need linked DiscordSRV
    @SerialName("need_discord_linked")
    val needDiscordLinked: Boolean = false,
    // Minimum time played on server required to add players rating
    @SerialName("min_time_on_server")
    val minTimeOnServer: Long = 0,
    // Minimum time on discord required to let rating on players
    @SerialName("min_time_on_discord")
    val minTimeOnDiscord: Long = 0,
    @SerialName("min_message_length")
    val minMessageLength: Int = 5,
    @SerialName("max_message_length")
    val maxMessageLength: Int = 30,
    @SerialName("trim_message_after")
    val trimMessageAfter: Int = 10,
    @SerialName("cut_words")
    val cutWords: Boolean = false,
    @SerialName("gui")
    val gui: Gui = Gui(),
    @SerialName("events")
    val events: Events = Events(),
    @SerialName("debug")
    val debug: Boolean = false
) {

    @Serializable
    data class Events(
        @SerialName("kill_player")
        val killPlayer: Event = Event()
    ) {
        @Serializable
        data class Event(
            @SerialName("change_by")
            val changeBy: Int = -1,
            @SerialName("enabled")
            val enabled: Boolean = false
        )
    }

    @Serializable
    data class Gui(
        @SerialName("show_first_connection")
        val showFirstConnection: Boolean = true,
        @SerialName("show_last_connection")
        val showLastConnection: Boolean = true,
        @SerialName("show_delete_report")
        val showDeleteReport: Boolean = true,
        @SerialName("format")
        val format: String = "yyyy-MM-dd",
        @SerialName("buttons")
        val buttons: Buttons = Buttons()
    ) {
        @Serializable
        data class Buttons(
            @SerialName("back")
            val back: Button = Button.Vanilla("PAPER"),
            @SerialName("prev")
            val prev: Button = Button.Vanilla("PAPER"),
            @SerialName("next")
            val next: Button = Button.Vanilla("PAPER"),
            @SerialName("sort")
            val sort: Button = Button.Vanilla("SUNFLOWER")
        ) {
            @Serializable
            sealed interface Button {
                @Serializable
                @SerialName("material")
                data class Vanilla(
                    @SerialName("material")
                    val material: String,
                    @SerialName("custom_model_data")
                    val customModelData: Int = 0
                ) : Button

                @Serializable
                @SerialName("items_adder")
                data class ItemsAdder(
                    @SerialName("namespace_id")
                    val namespaceId: ItemsAdderId
                ) : Button
            }
        }
    }
}

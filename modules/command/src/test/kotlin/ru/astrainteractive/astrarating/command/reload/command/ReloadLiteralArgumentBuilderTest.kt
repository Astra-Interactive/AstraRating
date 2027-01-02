@file:Suppress("FunctionNaming")

package ru.astrainteractive.astrarating.command.reload.command

import com.mojang.brigadier.CommandDispatcher
import net.kyori.adventure.text.Component
import ru.astrainteractive.astralibs.command.api.brigadier.command.MultiplatformCommand
import ru.astrainteractive.astralibs.command.api.exception.DefaultCommandExceptionHandler
import ru.astrainteractive.astralibs.command.api.reload.reloadCommand
import ru.astrainteractive.astralibs.lifecycle.Lifecycle
import ru.astrainteractive.astralibs.server.permission.Permission
import ru.astrainteractive.astralibs.testing.command.FakeMultiplatformCommands
import ru.astrainteractive.astralibs.testing.command.RecordingConsoleKCommandSender
import ru.astrainteractive.astrarating.core.settings.model.AstraRatingPermission
import ru.astrainteractive.astrarating.core.settings.model.AstraRatingTranslation
import ru.astrainteractive.klibs.kstorage.api.asCachedMutableKrate
import ru.astrainteractive.klibs.kstorage.api.impl.DefaultMutableKrate
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

class ReloadLiteralArgumentBuilderTest {
    private val translation = AstraRatingTranslation()
    private var reloadCount = 0
    private val plugin = Lifecycle.Lambda(onReload = { reloadCount++ })

    private fun executeReload(grantedPermissions: Set<Permission>): List<Component> {
        val sender = RecordingConsoleKCommandSender(
            grantedPermissions = grantedPermissions.mapTo(mutableSetOf(), Permission::value)
        )
        val rawCommand = MultiplatformCommand(FakeMultiplatformCommands(senderProvider = { sender }))
        val translationKrate = DefaultMutableKrate(factory = { translation }, loader = { null }).asCachedMutableKrate()
        val exceptionHandler = DefaultCommandExceptionHandler(
            multiplatformCommand = rawCommand,
            messagesProvider = { translationKrate.cachedValue.commandError }
        )
        val command = rawCommand
            .withFailureHandler(exceptionHandler::onFailure)
            .reloadCommand(
                alias = "aratingreload",
                permission = AstraRatingPermission.Reload,
                lifecycle = plugin,
                messagesProvider = { translationKrate.cachedValue.reload }
            )
        val dispatcher = CommandDispatcher<Any>()
        dispatcher.register(command)
        dispatcher.execute("aratingreload", Any())
        return sender.sentComponents
    }

    @Test
    fun GIVEN_sender_without_reload_permission_WHEN_reload_runs_THEN_plugin_is_not_reloaded() {
        val messages = executeReload(grantedPermissions = emptySet())

        assertEquals(listOf(translation.commandError.noPermission.toComponent(Locale.ROOT)), messages)
        assertEquals(0, reloadCount)
    }

    @Test
    fun GIVEN_sender_with_reload_permission_WHEN_reload_runs_THEN_plugin_is_reloaded_once() {
        val messages = executeReload(grantedPermissions = setOf(AstraRatingPermission.Reload))

        assertEquals(
            listOf(
                translation.reload.started.toComponent(Locale.ROOT),
                translation.reload.completed.toComponent(Locale.ROOT)
            ),
            messages
        )
        assertEquals(1, reloadCount)
    }
}

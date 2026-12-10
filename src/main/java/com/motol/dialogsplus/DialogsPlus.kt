package com.motol.dialogsplus

import com.mojang.brigadier.Command
import com.mojang.brigadier.arguments.StringArgumentType
import com.motol.dialogsplus.config.ConfigManager
import com.motol.dialogsplus.dialog.ActionExecutor
import com.motol.dialogsplus.storage.MenuManager
import com.motol.dialogsplus.update.UpdateChecker
import io.papermc.paper.command.brigadier.CommandSourceStack
import io.papermc.paper.command.brigadier.Commands
import io.papermc.paper.plugin.lifecycle.event.handler.LifecycleEventHandler
import io.papermc.paper.plugin.lifecycle.event.registrar.ReloadableRegistrarEvent
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents
import org.bukkit.entity.Player
import org.bukkit.plugin.java.JavaPlugin
import java.io.File

class DialogsPlus : JavaPlugin() {
    lateinit var menuManager: MenuManager
        private set
    private lateinit var configManager: ConfigManager
    private lateinit var menuOpener: MenuOpener
    private lateinit var dialogCommand: DialogCommand
    private lateinit var adminCommand: ReloadCommand
    private lateinit var updateChecker: UpdateChecker

    override fun onEnable() {
        logger.info("Dialogs+ enabled")

        if (!dataFolder.exists()) {
            dataFolder.mkdirs()
        }

        val readmeFile = File(dataFolder, "README.md")
        if (!readmeFile.exists()) {
            saveResource("README.md", false)
        }

        saveDefaultConfig()
        configManager = ConfigManager(config)

        menuManager = MenuManager(dataFolder, logger)
        menuManager.loadAll()

        val actionExecutor = ActionExecutor(menuManager)
        menuOpener = MenuOpener(menuManager, actionExecutor, configManager)

        updateChecker = UpdateChecker(this, configManager, file)
        server.pluginManager.registerEvents(updateChecker, this)
        updateChecker.start()

        dialogCommand = DialogCommand(menuOpener)
        adminCommand = ReloadCommand(menuManager, configManager, this, actionExecutor, updateChecker)

        server.pluginManager.registerEvents(PauseMenuListener(menuManager, actionExecutor, configManager), this)

        registerDynamicCommands()
    }

    private fun registerDynamicCommands() {
        lifecycleManager.registerEventHandler(
            LifecycleEvents.COMMANDS,
            LifecycleEventHandler<ReloadableRegistrarEvent<Commands>> { event ->
                val commands = event.registrar()
                commands.register("dialogs", "Opens the Dialogs+ menu", LegacyCommandAdapter("dialogs", dialogCommand))
                commands.register("dialogsplus", "Dialogs+ admin command", LegacyCommandAdapter("dialogsplus", adminCommand))

                for ((menuId, rawCommand) in configManager.commandMappings) {
                    if (rawCommand.isNullOrBlank()) {
                        continue
                    }

                    val label = rawCommand.removePrefix("/")

                    val opener = Command<CommandSourceStack> { ctx ->
                        val sender = ctx.source.sender
                        if (sender is Player) {
                            menuOpener.open(sender, menuId)
                        } else {
                            sender.sendPlainMessage("Players only.")
                        }
                        Command.SINGLE_SUCCESS
                    }

                    commands.register(
                        Commands.literal(label)
                            .executes(opener)
                            .then(
                                Commands.argument("args", StringArgumentType.greedyString())
                                    .executes(opener)
                            )
                            .build(),
                        "Opens the $menuId menu"
                    )
                }
            }
        )
    }

    override fun onDisable() {
        if (::updateChecker.isInitialized) {
            updateChecker.stop()
        }
        logger.info("Dialogs+ disabled")
    }
}
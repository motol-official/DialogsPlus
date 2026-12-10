package com.motol.dialogsplus

import com.motol.dialogsplus.config.ConfigManager
import com.motol.dialogsplus.dialog.ActionExecutor
import com.motol.dialogsplus.editor.MenuEditor
import com.motol.dialogsplus.storage.MenuManager
import com.motol.dialogsplus.update.UpdateChecker
import org.bukkit.command.Command
import org.bukkit.command.CommandSender
import org.bukkit.command.TabExecutor
import org.bukkit.entity.Player
import org.bukkit.plugin.java.JavaPlugin
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

class ReloadCommand(
    private val menuManager: MenuManager,
    private val config: ConfigManager,
    private val plugin: JavaPlugin,
    actionExecutor: ActionExecutor,
    private val updateChecker: UpdateChecker
) : TabExecutor {
    private val editor = MenuEditor(menuManager, actionExecutor)

    override fun onCommand(sender: CommandSender, command: Command, label: String, args: Array<String>): Boolean {
        if (args.isNotEmpty() && args[0].equals("edit", ignoreCase = true)) {
            if (sender !is Player) {
                sender.sendMessage("The editor can only be used in-game.")
                return true
            }
            if (!sender.hasPermission(MenuEditor.PERMISSION)) {
                sender.sendMessage(config.getMessage("no-permission"))
                return true
            }
            if (args.size >= 2) {
                editor.open(sender, args[1])
            } else {
                editor.open(sender)
            }
            return true
        }

        if (args.isNotEmpty() && args[0].equals("notifier", ignoreCase = true)) {
            handleNotifier(sender, args)
            return true
        }

        if (!sender.hasPermission(config.reloadPermission)) {
            sender.sendMessage(config.getMessage("no-permission"))
            return true
        }

        if (args.isEmpty()) {
            sender.sendMessage(USAGE)
            return true
        }

        when (args[0].lowercase()) {
            "reload" -> {
                menuManager.loadAll()
                sender.sendMessage(config.getMessage("reload-success"))
            }

            "export" -> {
                if (args.size < 2) {
                    sender.sendMessage("Usage: /dialogsplus export <menu-id>")
                    return true
                }
                exportMenu(sender, args[1])
            }

            "import" -> {
                if (args.size < 2) {
                    sender.sendMessage("Usage: /dialogsplus import <filename.yml>")
                    return true
                }
                importMenu(sender, args[1])
            }

            else -> sender.sendMessage(USAGE)
        }

        return true
    }

    override fun onTabComplete(
        sender: CommandSender,
        command: Command,
        alias: String,
        args: Array<String>
    ): List<String> {
        if (args.size == 1) {
            val typed = args[0].lowercase()
            return SUBCOMMANDS.filter { it.startsWith(typed) }
        }
        if (args.size == 2 && args[0].equals("notifier", ignoreCase = true)) {
            val typed = args[1].lowercase()
            return NOTIFIER_OPTIONS.filter { it.startsWith(typed) }
        }
        if (args.size == 3 && args[0].equals("notifier", ignoreCase = true) && args[1].equals("auto", ignoreCase = true)) {
            val typed = args[2].lowercase()
            return TOGGLE_OPTIONS.filter { it.startsWith(typed) }
        }
        return emptyList()
    }

    private fun handleNotifier(sender: CommandSender, args: Array<String>) {
        if (!sender.hasPermission(UpdateChecker.PERMISSION)) {
            sender.sendMessage(config.getMessage("no-permission"))
            return
        }

        when (args.getOrNull(1)?.lowercase()) {
            "on" -> {
                updateChecker.setEnabled(true)
                sender.sendMessage(config.format("&aUpdate notifier enabled."))
                updateChecker.check(sender)
            }

            "off" -> {
                updateChecker.setEnabled(false)
                sender.sendMessage(config.format("&cUpdate notifier disabled."))
            }

            "check" -> {
                sender.sendMessage(config.format("&7Checking for updates..."))
                updateChecker.check(sender)
            }

            "status" -> updateChecker.status(sender)

            "download" -> updateChecker.download(sender)

            "auto" -> when (args.getOrNull(2)?.lowercase()) {
                "on" -> {
                    updateChecker.setAutoDownload(true)
                    sender.sendMessage(config.format("&aAuto-download enabled. Updates are downloaded and installed on the next restart."))
                }

                "off" -> {
                    updateChecker.setAutoDownload(false)
                    sender.sendMessage(config.format("&cAuto-download disabled."))
                }

                else -> sender.sendMessage("Usage: /dialogsplus notifier auto <on|off>")
            }

            else -> sender.sendMessage(NOTIFIER_USAGE)
        }
    }

    private fun exportMenu(sender: CommandSender, menuId: String) {
        val source = File(plugin.dataFolder, "menus/$menuId.yml")
        if (!source.exists()) {
            sender.sendMessage("No menu file found for id: $menuId")
            return
        }

        val exportsFolder = File(plugin.dataFolder, "exports")
        if (!exportsFolder.exists()) {
            exportsFolder.mkdirs()
        }

        val target = File(exportsFolder, "$menuId.yml")
        try {
            Files.copy(source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            sender.sendMessage("Exported to plugins/DialogsPlus/exports/$menuId.yml")
        } catch (e: IOException) {
            sender.sendMessage("Export failed: ${e.message}")
        }
    }

    private fun importMenu(sender: CommandSender, fileName: String) {
        val importsFolder = File(plugin.dataFolder, "imports")
        if (!importsFolder.exists()) {
            importsFolder.mkdirs()
        }

        val source = File(importsFolder, fileName)
        if (!source.exists()) {
            sender.sendMessage("Place the file in plugins/DialogsPlus/imports/ first: $fileName")
            return
        }

        val target = File(plugin.dataFolder, "menus/$fileName")
        try {
            Files.copy(source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            menuManager.loadAll()
            sender.sendMessage("Imported and loaded: $fileName")
        } catch (e: IOException) {
            sender.sendMessage("Import failed: ${e.message}")
        }
    }

    companion object {
        private const val USAGE = "Usage: /dialogsplus <reload|export|import|edit|notifier> ..."
        private const val NOTIFIER_USAGE = "Usage: /dialogsplus notifier <on|off|check|status|download|auto>"
        private val SUBCOMMANDS = listOf("reload", "export", "import", "edit", "notifier")
        private val NOTIFIER_OPTIONS = listOf("on", "off", "check", "status", "download", "auto")
        private val TOGGLE_OPTIONS = listOf("on", "off")
    }
}
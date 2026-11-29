package com.motol.dialogsplus

import com.motol.dialogsplus.config.ConfigManager
import com.motol.dialogsplus.dialog.ActionExecutor
import com.motol.dialogsplus.editor.MenuEditor
import com.motol.dialogsplus.storage.MenuManager
import org.bukkit.command.Command
import org.bukkit.command.CommandExecutor
import org.bukkit.command.CommandSender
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
    actionExecutor: ActionExecutor
) : CommandExecutor {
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

        if (!sender.hasPermission(config.reloadPermission)) {
            sender.sendMessage(config.getMessage("no-permission"))
            return true
        }

        if (args.isEmpty()) {
            sender.sendMessage("Usage: /dialogsplus <reload|export|import|edit> ...")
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

            else -> sender.sendMessage("Usage: /dialogsplus <reload|export|import|edit> ...")
        }

        return true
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
}

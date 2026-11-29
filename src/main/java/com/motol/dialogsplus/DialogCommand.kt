package com.motol.dialogsplus

import org.bukkit.Bukkit
import org.bukkit.command.Command
import org.bukkit.command.CommandSender
import org.bukkit.command.TabExecutor
import org.bukkit.entity.Player

class DialogCommand(private val menuOpener: MenuOpener) : TabExecutor {
    override fun onCommand(sender: CommandSender, command: Command, label: String, args: Array<String>): Boolean {
        val menuId = if (args.isNotEmpty()) args[0] else "main"

        if (args.size >= 2) {
            val targets = resolveTargets(sender, args[1]) ?: return true
            if (targets.isEmpty()) {
                sender.sendMessage("No matching players found for '${args[1]}'.")
                return true
            }

            val onlySelf = targets.size == 1 && sender is Player && targets[0] == sender
            if (!onlySelf && !sender.hasPermission(OTHERS_PERMISSION)) {
                sender.sendMessage("You don't have permission to open menus for other players.")
                return true
            }

            for (target in targets) {
                menuOpener.open(target, menuId)
            }
            sender.sendMessage("Opened '$menuId' for ${targets.size}" + if (targets.size == 1) " player." else " players.")
            return true
        }

        if (sender !is Player) {
            sender.sendMessage("Usage from console: /dialogs <menu-id> <player|selector>")
            return true
        }

        menuOpener.open(sender, menuId)
        return true
    }

    private fun resolveTargets(sender: CommandSender, input: String): List<Player>? {
        if (input.startsWith("@")) {
            return try {
                Bukkit.selectEntities(sender, input).filterIsInstance<Player>()
            } catch (e: IllegalArgumentException) {
                sender.sendMessage("Invalid selector: $input")
                null
            }
        }

        val target = Bukkit.getPlayerExact(input)
        return if (target != null) listOf(target) else emptyList()
    }

    override fun onTabComplete(
        sender: CommandSender,
        command: Command,
        alias: String,
        args: Array<String>
    ): List<String> {
        if (args.size != 2) {
            return emptyList()
        }

        val typed = args[1].lowercase()
        val options = SELECTORS + Bukkit.getOnlinePlayers().map { it.name }
        return options.filter { it.lowercase().startsWith(typed) }
    }

    companion object {
        private const val OTHERS_PERMISSION = "dialogsplus.open.others"
        private val SELECTORS = listOf("@a", "@p", "@s", "@r")
    }
}

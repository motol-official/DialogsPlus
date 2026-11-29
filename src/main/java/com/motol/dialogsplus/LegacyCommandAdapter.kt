package com.motol.dialogsplus

import io.papermc.paper.command.brigadier.BasicCommand
import io.papermc.paper.command.brigadier.CommandSourceStack
import org.bukkit.command.Command
import org.bukkit.command.CommandExecutor
import org.bukkit.command.CommandSender
import org.bukkit.command.TabExecutor

class LegacyCommandAdapter(
    private val label: String,
    private val executor: CommandExecutor
) : BasicCommand {
    private val stub = object : Command(label) {
        override fun execute(sender: CommandSender, commandLabel: String, args: Array<out String>): Boolean = false
    }

    override fun execute(stack: CommandSourceStack, args: Array<String>) {
        executor.onCommand(stack.sender, stub, label, args)
    }

    override fun suggest(stack: CommandSourceStack, args: Array<String>): Collection<String> {
        val tab = executor as? TabExecutor ?: return emptyList()
        return tab.onTabComplete(stack.sender, stub, label, args) ?: emptyList()
    }
}

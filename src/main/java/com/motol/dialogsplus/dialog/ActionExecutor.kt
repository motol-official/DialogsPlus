package com.motol.dialogsplus.dialog

import com.motol.dialogsplus.model.Menu
import com.motol.dialogsplus.model.MenuAction
import com.motol.dialogsplus.model.MenuComponent
import com.motol.dialogsplus.storage.MenuManager
import io.papermc.paper.dialog.DialogResponseView
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.event.ClickEvent
import org.bukkit.Bukkit
import org.bukkit.entity.Player

class ActionExecutor(private val menuManager: MenuManager) {
    fun execute(player: Player, menu: Menu, component: MenuComponent, view: DialogResponseView?) {
        for (action in component.actions) {
            val type = action.type ?: continue
            when (type) {
                MenuAction.Type.RUN_COMMAND -> player.performCommand(substitute(action.command, menu, view))

                MenuAction.Type.RUN_COMMAND_AS_CONSOLE -> Bukkit.dispatchCommand(
                    Bukkit.getConsoleSender(),
                    substitute(action.command, menu, view)
                )

                MenuAction.Type.CLOSE -> player.closeDialog()

                MenuAction.Type.SEND_MESSAGE -> player.sendMessage(
                    TextFormatter.parse(substitute(action.message, menu, view, sanitize = true), player)
                )

                MenuAction.Type.OPEN_MENU -> {
                    val target = menuManager.getMenu(action.target)
                    if (target != null) {
                        player.showDialog(DialogBuilder.build(target, player, this::execute))
                    }
                }

                MenuAction.Type.OPEN_URL -> {
                    val url = substitute(action.url, menu, view)
                    player.sendMessage(
                        Component.text("Click here to open the link")
                            .clickEvent(ClickEvent.openUrl(url))
                    )
                }

                MenuAction.Type.SUGGEST_COMMAND -> {
                    val cmd = substitute(action.command, menu, view)
                    player.sendMessage(
                        Component.text("Click here to run: $cmd")
                            .clickEvent(ClickEvent.suggestCommand(cmd))
                    )
                }
            }
        }
    }

    private fun substitute(
        template: String?,
        menu: Menu,
        view: DialogResponseView?,
        sanitize: Boolean = false
    ): String {
        if (template == null) {
            return ""
        }
        if (template.indexOf('{') < 0) {
            return template
        }
        var result: String = template
        for (input in menu.components) {
            val token = "{${input.id}}"
            if (!result.contains(token)) {
                continue
            }
            val key = "f_${input.id}"
            val value = when (input.type) {
                MenuComponent.Type.TEXT_INPUT, MenuComponent.Type.SINGLE_OPTION_INPUT -> view?.getText(key) ?: ""
                MenuComponent.Type.BOOLEAN_INPUT -> view?.getBoolean(key)?.toString() ?: ""
                MenuComponent.Type.NUMBER_INPUT -> view?.getFloat(key)?.toString() ?: ""
                else -> ""
            }
            result = result.replace(token, if (sanitize) TextFormatter.sanitizeInput(value) else value)
        }
        return result
    }
}

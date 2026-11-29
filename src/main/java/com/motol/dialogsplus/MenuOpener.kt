package com.motol.dialogsplus

import com.motol.dialogsplus.config.ConfigManager
import com.motol.dialogsplus.dialog.ActionExecutor
import com.motol.dialogsplus.dialog.DialogBuilder
import com.motol.dialogsplus.storage.MenuManager
import org.bukkit.entity.Player

class MenuOpener(
    private val menuManager: MenuManager,
    private val actionExecutor: ActionExecutor,
    private val config: ConfigManager
) {
    fun open(player: Player, menuId: String?) {
        if (!player.hasPermission(config.useDialogsPermission)) {
            player.sendMessage(config.getMessage("no-permission"))
            return
        }

        val menu = menuManager.getMenu(menuId)
        if (menu == null) {
            player.sendMessage(config.getMessage("menu-not-found"))
            return
        }

        val permission = menu.permission
        if (!permission.isNullOrBlank() && !player.hasPermission(permission)) {
            player.sendMessage(config.getMessage("no-permission"))
            return
        }

        player.showDialog(DialogBuilder.build(menu, player, actionExecutor::execute))
    }
}

package com.motol.dialogsplus

import com.motol.dialogsplus.config.ConfigManager
import com.motol.dialogsplus.dialog.ActionExecutor
import com.motol.dialogsplus.dialog.PauseMenu
import com.motol.dialogsplus.model.MenuComponent
import com.motol.dialogsplus.storage.MenuManager
import io.papermc.paper.connection.PlayerGameConnection
import io.papermc.paper.event.player.PlayerCustomClickEvent
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener

class PauseMenuListener(
    private val menuManager: MenuManager,
    private val actionExecutor: ActionExecutor,
    private val config: ConfigManager
) : Listener {

    @EventHandler
    fun onCustomClick(event: PlayerCustomClickEvent) {
        val id = event.identifier
        if (id.namespace() != PauseMenu.NAMESPACE || !id.value().startsWith(PauseMenu.CLICK_PREFIX)) {
            return
        }
        val player = (event.commonConnection as? PlayerGameConnection)?.player ?: return

        if (!player.hasPermission(config.useDialogsPermission)) {
            player.sendMessage(config.getMessage("no-permission"))
            return
        }

        val menu = menuManager.getMenu(config.pauseMenuId) ?: return
        val menuPermission = menu.permission
        if (!menuPermission.isNullOrBlank() && !player.hasPermission(menuPermission)) {
            player.sendMessage(config.getMessage("no-permission"))
            return
        }

        val componentId = id.value().removePrefix(PauseMenu.CLICK_PREFIX)
        val component = menu.components.firstOrNull {
            it.type == MenuComponent.Type.BUTTON && it.id.lowercase() == componentId
        } ?: return

        val componentPermission = component.permission
        if (!componentPermission.isNullOrBlank() && !player.hasPermission(componentPermission)) {
            player.sendMessage(config.getMessage("no-permission"))
            return
        }

        actionExecutor.execute(player, menu, component, event.dialogResponseView)
    }
}

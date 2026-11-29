package com.motol.dialogsplus

import com.motol.dialogsplus.dialog.DialogBuilder
import com.motol.dialogsplus.dialog.PauseMenu
import com.motol.dialogsplus.model.Menu
import com.motol.dialogsplus.storage.MenuLoader
import io.papermc.paper.dialog.Dialog
import io.papermc.paper.plugin.bootstrap.BootstrapContext
import io.papermc.paper.plugin.bootstrap.PluginBootstrap
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents
import io.papermc.paper.registry.RegistryKey
import io.papermc.paper.registry.TypedKey
import io.papermc.paper.registry.data.dialog.action.DialogAction
import io.papermc.paper.registry.event.RegistryEvents
import io.papermc.paper.registry.keys.DialogKeys
import io.papermc.paper.registry.keys.tags.DialogTagKeys
import org.bukkit.configuration.file.YamlConfiguration
import java.io.File

class DialogsPlusBootstrap : PluginBootstrap {
    override fun bootstrap(context: BootstrapContext) {
        val dataDir = context.dataDirectory.toFile()
        val configFile = File(dataDir, "config.yml")
        if (!configFile.exists()) {
            return
        }
        val config = YamlConfiguration.loadConfiguration(configFile)
        if (!config.getBoolean("pause-menu.enabled", false)) {
            return
        }

        val menuId = config.getString("pause-menu.menu", "main") ?: "main"
        val menu = findMenu(File(dataDir, "menus"), menuId)
        if (menu == null) {
            context.logger.warn("pause-menu is enabled but no menu with id '{}' was found in menus/", menuId)
            return
        }

        val buttonName = config.getString("pause-menu.name", "Button") ?: ""
        if (buttonName.isNotBlank()) {
            menu.externalTitle = buttonName
        }

        val (base, type) = DialogBuilder.assemble(menu, null) { component ->
            DialogBuilder.buildButton(component, null) { builder ->
                builder.action(DialogAction.customClick(PauseMenu.clickKey(component.id), null))
            }
        }

        val dialogKey: TypedKey<Dialog> = DialogKeys.create(PauseMenu.DIALOG_KEY)

        context.lifecycleManager.registerEventHandler(
            RegistryEvents.DIALOG.compose().newHandler { event ->
                event.registry().register(dialogKey) { builder ->
                    builder.base(base).type(type)
                }
            }
        )

        context.lifecycleManager.registerEventHandler(
            LifecycleEvents.TAGS.postFlatten(RegistryKey.DIALOG)
        ) { event ->
            event.registrar().addToTag(DialogTagKeys.PAUSE_SCREEN_ADDITIONS, listOf(dialogKey))
        }
    }

    private fun findMenu(folder: File, id: String): Menu? {
        val files = folder.listFiles { _, name -> name.endsWith(".yml") } ?: return null
        for (file in files) {
            try {
                val menu = MenuLoader.load(file)
                if (menu.id == id) {
                    return menu
                }
            } catch (e: Exception) {
            }
        }
        return null
    }
}

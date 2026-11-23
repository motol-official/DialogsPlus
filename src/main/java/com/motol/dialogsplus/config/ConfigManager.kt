package com.motol.dialogsplus.config

import org.bukkit.ChatColor
import org.bukkit.configuration.file.FileConfiguration

class ConfigManager(config: FileConfiguration) {
    val isDebug: Boolean = config.getBoolean("settings.debug", false)

    val defaultMenu: String = config.getString("settings.default-menu", "main") ?: "main"

    val isIconsEnabled: Boolean = config.getBoolean("icons.enabled", true)

    val isIconTooltipShown: Boolean = config.getBoolean("icons.show-tooltip", true)

    val reloadPermission: String = config.getString("permissions.reload", "dialogsplus.reload") ?: "dialogsplus.reload"

    val useDialogsPermission: String =
        config.getString("permissions.use-dialogs-command", "dialogsplus.use") ?: "dialogsplus.use"

    private val prefix: String = config.getString("messages.prefix", "") ?: ""

    private val fallbackMessage: String = ChatColor.translateAlternateColorCodes('&', prefix)

    private val messages: Map<String, String> =
        config.getConfigurationSection("messages")?.getKeys(false)?.associateWith {
            ChatColor.translateAlternateColorCodes('&', prefix + (config.getString("messages.$it") ?: ""))
        } ?: emptyMap()

    val commandMappings: Map<String, String?> =
        config.getConfigurationSection("commands")?.let { section ->
            section.getKeys(false).associateWith { section.getString(it) }
        } ?: emptyMap()

    fun getMessage(key: String): String {
        return messages[key] ?: fallbackMessage
    }
}
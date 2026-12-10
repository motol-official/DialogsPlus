package com.motol.dialogsplus.config

import com.motol.dialogsplus.dialog.TextFormatter
import net.kyori.adventure.text.Component
import org.bukkit.configuration.file.FileConfiguration

class ConfigManager(config: FileConfiguration) {
    val isDebug: Boolean = config.getBoolean("settings.debug", false)

    val defaultMenu: String = config.getString("settings.default-menu", "main") ?: "main"

    val isPauseMenuEnabled: Boolean = config.getBoolean("pause-menu.enabled", false)

    val pauseMenuId: String = config.getString("pause-menu.menu", "main") ?: "main"

    val isIconsEnabled: Boolean = config.getBoolean("icons.enabled", true)

    val isIconTooltipShown: Boolean = config.getBoolean("icons.show-tooltip", true)

    val reloadPermission: String = config.getString("permissions.reload", "dialogsplus.reload") ?: "dialogsplus.reload"

    val useDialogsPermission: String =
        config.getString("permissions.use-dialogs-command", "dialogsplus.use") ?: "dialogsplus.use"

    val updateEnabled: Boolean = config.getBoolean("update-checker.enabled", true)

    val updateAutoDownload: Boolean = config.getBoolean("update-checker.auto-download", true)

    val updateIntervalHours: Int = config.getInt("update-checker.interval-hours", 6)

    val updateNotifyOnJoin: Boolean = config.getBoolean("update-checker.notify-on-join", true)

    private val prefix: String = config.getString("messages.prefix", "") ?: ""

    private val fallbackMessage: Component = TextFormatter.parse(prefix)

    private val messages: Map<String, Component> =
        config.getConfigurationSection("messages")?.getKeys(false)?.associateWith {
            TextFormatter.parse(prefix + (config.getString("messages.$it") ?: ""))
        } ?: emptyMap()

    val commandMappings: Map<String, String?> =
        config.getConfigurationSection("commands")?.let { section ->
            section.getKeys(false).associateWith { section.getString(it) }
        } ?: emptyMap()

    fun getMessage(key: String): Component {
        return messages[key] ?: fallbackMessage
    }

    fun format(text: String): Component {
        return TextFormatter.parse(prefix + text)
    }
}
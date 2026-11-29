package com.motol.dialogsplus.dialog

import me.clip.placeholderapi.PlaceholderAPI
import org.bukkit.Bukkit
import org.bukkit.entity.Player

object PlaceholderSupport {
    private val enabled: Boolean = Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")

    fun apply(player: Player, text: String): String {
        if (!enabled) {
            return text
        }
        return try {
            PlaceholderAPI.setPlaceholders(player, text)
        } catch (t: Throwable) {
            text
        }
    }
}

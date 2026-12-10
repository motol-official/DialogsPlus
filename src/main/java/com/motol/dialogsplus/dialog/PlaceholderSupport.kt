package com.motol.dialogsplus.dialog

import me.clip.placeholderapi.PlaceholderAPI
import org.bukkit.Bukkit
import org.bukkit.entity.Player

object PlaceholderSupport {
    fun apply(player: Player, text: String): String {
        if (text.indexOf('%') < 0) {
            return text
        }
        if (!Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            return text
        }
        return try {
            PlaceholderAPI.setPlaceholders(player, text)
        } catch (t: Throwable) {
            text
        }
    }
}
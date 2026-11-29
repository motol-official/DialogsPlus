package com.motol.dialogsplus.dialog

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.minimessage.MiniMessage
import org.bukkit.entity.Player

object TextFormatter {
    private val mini = MiniMessage.miniMessage()

    private val TOKEN = Regex(
        "<[^<>]*>|[&§](?:#([0-9a-fA-F]{6})|[xX]((?:[&§][0-9a-fA-F]){6})|([0-9a-fA-Fk-oK-OrR]))"
    )

    private val COLOURS = mapOf(
        '0' to "black", '1' to "dark_blue", '2' to "dark_green", '3' to "dark_aqua",
        '4' to "dark_red", '5' to "dark_purple", '6' to "gold", '7' to "gray",
        '8' to "dark_gray", '9' to "blue", 'a' to "green", 'b' to "aqua",
        'c' to "red", 'd' to "light_purple", 'e' to "yellow", 'f' to "white"
    )

    private val FORMATS = mapOf(
        'k' to "obfuscated", 'l' to "bold", 'm' to "strikethrough",
        'n' to "underlined", 'o' to "italic"
    )

    fun parse(text: String?, viewer: Player? = null): Component {
        if (text.isNullOrEmpty()) {
            return Component.empty()
        }
        val withPlaceholders = if (viewer != null) PlaceholderSupport.apply(viewer, text) else text
        return try {
            mini.deserialize(legacyToMini(withPlaceholders))
        } catch (e: Exception) {
            Component.text(withPlaceholders)
        }
    }

    fun sanitizeInput(value: String): String {
        val noCodes = TOKEN.replace(value) { m -> if (m.value.startsWith("<")) m.value else "" }
        return mini.escapeTags(noCodes)
    }

    private fun legacyToMini(input: String): String {
        if (input.indexOf('&') < 0 && input.indexOf('§') < 0) {
            return input
        }
        val out = StringBuilder(input.length + 16)
        var styled = false
        var last = 0

        for (m in TOKEN.findAll(input)) {
            out.append(input, last, m.range.first)
            last = m.range.last + 1

            if (m.value.startsWith("<")) {
                out.append(m.value)
                continue
            }

            val hex = m.groups[1]?.value
                ?: m.groups[2]?.value?.filter { it != '&' && it != '§' }
            if (hex != null) {
                if (styled) out.append("<reset>")
                out.append("<#").append(hex.lowercase()).append('>')
                styled = true
                continue
            }

            val code = m.groups[3]!!.value[0].lowercaseChar()
            when {
                code == 'r' -> {
                    out.append("<reset>")
                    styled = false
                }
                COLOURS.containsKey(code) -> {
                    if (styled) out.append("<reset>")
                    out.append('<').append(COLOURS[code]).append('>')
                    styled = true
                }
                else -> {
                    out.append('<').append(FORMATS[code]).append('>')
                    styled = true
                }
            }
        }
        out.append(input, last, input.length)
        return out.toString()
    }
}

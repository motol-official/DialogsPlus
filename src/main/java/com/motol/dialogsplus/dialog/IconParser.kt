package com.motol.dialogsplus.dialog

import net.kyori.adventure.key.InvalidKeyException
import net.kyori.adventure.key.Key
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.`object`.ObjectContents
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.entity.Player
import java.util.UUID

object IconParser {
    private const val NAMESPACE = "minecraft"
    private val BLOCKS_ATLAS = Key.key(NAMESPACE, "blocks")
    private val ITEMS_ATLAS = Key.key(NAMESPACE, "items")
    private val SPRITE_OVERRIDES: Map<Material, String> = mapOf(
        Material.GRASS_BLOCK to "block/grass_block_side",
        Material.PODZOL to "block/podzol_side",
        Material.MYCELIUM to "block/mycelium_side",
        Material.DIRT_PATH to "block/dirt_path_side",
        Material.CRAFTING_TABLE to "block/crafting_table_front",
        Material.FURNACE to "block/furnace_front",
        Material.TNT to "block/tnt_side",
        Material.PUMPKIN to "block/pumpkin_side",
        Material.MELON to "block/melon_side",
        Material.HAY_BLOCK to "block/hay_block_side",
        Material.BARRIER to "item/barrier"
    )

    fun toComponent(icon: String?, viewer: Player?): Component? {
        if (viewer != null) {
            return resolve(icon, viewer)
        }
        return try {
            resolve(icon, null)
        } catch (t: Throwable) {
            null
        }
    }

    private fun resolve(icon: String?, viewer: Player?): Component? {
        if (icon.isNullOrBlank()) {
            return null
        }
        val trimmed = icon.trim()
        val lower = trimmed.lowercase()

        if (lower == "player_head:{self}") {
            return viewer?.let { Component.`object`(ObjectContents.playerHead(it.uniqueId)) }
        }
        if (lower.startsWith("player_head:")) {
            val name = trimmed.substring("player_head:".length)
            val id = resolveUuid(name) ?: return null
            return Component.`object`(ObjectContents.playerHead(id))
        }

        if (lower.startsWith("sprite:")) {
            return spriteComponent(lower.substring("sprite:".length))
        }

        val material = Material.matchMaterial(trimmed) ?: return null
        val defaultPath = (if (material.isBlock) "block/" else "item/") + material.key.key
        val path = SPRITE_OVERRIDES[material] ?: defaultPath
        return spriteComponent(path)
    }

    private fun spriteComponent(raw: String): Component? {
        return try {
            val colon = raw.indexOf(':')
            val namespace = if (colon >= 0) raw.substring(0, colon) else NAMESPACE
            val path = if (colon >= 0) raw.substring(colon + 1) else raw
            val sprite = Key.key(namespace, path)
            val atlas = if (path.startsWith("item/")) ITEMS_ATLAS else BLOCKS_ATLAS
            Component.`object`(ObjectContents.sprite(atlas, sprite))
        } catch (e: InvalidKeyException) {
            null
        }
    }

    private fun resolveUuid(name: String): UUID? {
        if (name.isBlank()) {
            return null
        }
        val online = Bukkit.getPlayerExact(name)
        if (online != null) {
            return online.uniqueId
        }
        val cached = Bukkit.getOfflinePlayerIfCached(name)
        if (cached != null) {
            return cached.uniqueId
        }
        return Bukkit.getOfflinePlayer(name).uniqueId
    }
}

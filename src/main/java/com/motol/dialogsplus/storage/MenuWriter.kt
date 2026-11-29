package com.motol.dialogsplus.storage

import com.motol.dialogsplus.model.Menu
import com.motol.dialogsplus.model.MenuAction
import com.motol.dialogsplus.model.MenuComponent
import org.bukkit.configuration.file.YamlConfiguration
import java.io.File
import java.nio.charset.StandardCharsets
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

object MenuWriter {
    fun save(menu: Menu, target: File, backupsFolder: File) {
        if (target.exists()) {
            val original = File(backupsFolder, "${menu.id}.original.yml")
            if (!original.exists()) {
                backupsFolder.mkdirs()
                Files.copy(target.toPath(), original.toPath())
            }
        }

        val yaml = YamlConfiguration()
        yaml.set("id", menu.id)
        yaml.set("title", menu.title)
        if (!menu.externalTitle.isNullOrBlank()) {
            yaml.set("external-title", menu.externalTitle)
        }
        yaml.set("can-close-with-escape", menu.canCloseWithEscape)
        if (!menu.permission.isNullOrBlank()) {
            yaml.set("permission", menu.permission)
        }
        yaml.set("body", ArrayList(menu.body))
        yaml.set("components", menu.components.map { componentToMap(it) })

        val targetPath = target.toPath()
        val tmp = targetPath.resolveSibling(target.name + ".tmp")
        Files.writeString(tmp, yaml.saveToString(), StandardCharsets.UTF_8)
        try {
            Files.move(tmp, targetPath, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } catch (e: AtomicMoveNotSupportedException) {
            Files.move(tmp, targetPath, StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private fun componentToMap(c: MenuComponent): Map<String, Any?> {
        val map = LinkedHashMap<String, Any?>()
        map["id"] = c.id
        val type = c.type
        if (type != null) {
            map["type"] = type.name
        }
        if (c.label.isNotBlank()) map["label"] = c.label
        if (!c.icon.isNullOrBlank()) map["icon"] = c.icon
        if (!c.tooltip.isNullOrBlank()) map["tooltip"] = c.tooltip
        if (!c.placeholder.isNullOrBlank()) map["placeholder"] = c.placeholder
        if (!c.permission.isNullOrBlank()) map["permission"] = c.permission
        if (c.min != null) map["min"] = c.min
        if (c.max != null) map["max"] = c.max
        if (c.step != null) map["step"] = c.step
        if (c.initial != null) map["initial"] = c.initial
        if (c.options.isNotEmpty()) {
            map["options"] = ArrayList(c.options)
        }
        if (c.actions.isNotEmpty()) {
            map["actions"] = c.actions.map { actionToMap(it) }
        }
        return map
    }

    private fun actionToMap(a: MenuAction): Map<String, Any?> {
        val map = LinkedHashMap<String, Any?>()
        val type = a.type
        if (type != null) map["type"] = type.name
        if (!a.command.isNullOrBlank()) map["command"] = a.command
        if (!a.target.isNullOrBlank()) map["target"] = a.target
        if (!a.message.isNullOrBlank()) map["message"] = a.message
        if (!a.url.isNullOrBlank()) map["url"] = a.url
        return map
    }
}

package com.motol.dialogsplus.storage

import com.motol.dialogsplus.model.Menu
import com.motol.dialogsplus.model.MenuAction
import com.motol.dialogsplus.model.MenuComponent
import org.bukkit.configuration.ConfigurationSection
import org.bukkit.configuration.file.YamlConfiguration
import java.io.File

object MenuLoader {
    fun load(file: File): Menu {
        val yaml = YamlConfiguration.loadConfiguration(file)

        val menu = Menu()
        menu.id = yaml.getString("id") ?: ""
        menu.title = yaml.getString("title") ?: ""
        menu.externalTitle = yaml.getString("external-title")
        menu.canCloseWithEscape = yaml.getBoolean("can-close-with-escape", true)
        menu.body = yaml.getStringList("body")
        menu.permission = yaml.getString("permission")
        menu.components = toSections(yaml.getList("components"))
            .map { loadComponent(it) }
            .filterNot { it.isLegacyClose }
            .toMutableList()

        return menu
    }

    private fun toSections(raw: List<*>?): List<ConfigurationSection> {
        if (raw == null) {
            return emptyList()
        }
        val result = ArrayList<ConfigurationSection>()
        for (obj in raw) {
            if (obj is ConfigurationSection) {
                result.add(obj)
            } else if (obj is Map<*, *>) {
                val temp = YamlConfiguration()
                for ((key, value) in obj) {
                    temp.set(key.toString(), value)
                }
                result.add(temp)
            }
        }
        return result
    }

    private fun loadComponent(section: ConfigurationSection): MenuComponent {
        val component = MenuComponent()
        component.id = section.getString("id") ?: ""
        component.label = section.getString("label") ?: ""
        component.icon = section.getString("icon")
        component.tooltip = section.getString("tooltip")
        component.placeholder = section.getString("placeholder")
        component.permission = section.getString("permission")

        if (section.contains("min")) {
            component.min = section.getDouble("min")
        }
        if (section.contains("max")) {
            component.max = section.getDouble("max")
        }
        if (section.contains("step")) {
            component.step = section.getDouble("step")
        }
        if (section.contains("initial")) {
            component.initial = section.getDouble("initial")
        }
        component.options = section.getStringList("options")

        val typeStr = section.getString("type")
        if (typeStr != null) {
            component.type = MenuComponent.Type.valueOf(typeStr.uppercase())
        }

        component.actions = toSections(section.getList("actions")).map { loadAction(it) }.toMutableList()

        return component
    }

    private fun loadAction(section: ConfigurationSection): MenuAction {
        val action = MenuAction()

        val typeStr = section.getString("type")
        if (typeStr != null) {
            action.type = MenuAction.Type.valueOf(typeStr.uppercase())
        }

        action.command = section.getString("command")
        action.target = section.getString("target")
        action.message = section.getString("message")
        action.url = section.getString("url")

        return action
    }
}

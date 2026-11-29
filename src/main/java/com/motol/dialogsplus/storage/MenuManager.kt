package com.motol.dialogsplus.storage

import com.motol.dialogsplus.model.Menu
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.logging.Logger

class MenuManager(dataFolder: File, private val logger: Logger) {
    private val menusFolder = File(dataFolder, "menus")
    private val backupsFolder = File(dataFolder, "backups")
    private val menus = HashMap<String, Menu>()
    private val files = HashMap<String, File>()

    val allMenus: Map<String, Menu>
        get() = menus

    fun loadAll() {
        menus.clear()
        files.clear()

        if (!menusFolder.exists()) {
            menusFolder.mkdirs()
            return
        }

        val found = menusFolder.listFiles { _, name -> name.endsWith(".yml") } ?: return

        for (file in found) {
            try {
                val menu = MenuLoader.load(file)
                if (menu.id.isBlank()) {
                    logger.warning("Skipping ${file.name}: missing 'id' field.")
                    continue
                }
                if (menus.containsKey(menu.id)) {
                    logger.warning(
                        "Duplicate menu id '${menu.id}' in ${file.name} (already loaded from ${files[menu.id]?.name}), overwriting."
                    )
                }
                menus[menu.id] = menu
                files[menu.id] = file
                logger.info("Loaded menu: ${menu.id}")
            } catch (e: Exception) {
                logger.warning("Failed to load menu from ${file.name}: ${e.message}")
            }
        }
    }

    fun getMenu(id: String?): Menu? {
        return if (id == null) null else menus[id]
    }

    fun getFile(id: String): File? {
        return files[id]
    }

    fun save(menu: Menu) {
        if (!menusFolder.exists()) {
            menusFolder.mkdirs()
        }
        val file = files[menu.id] ?: File(menusFolder, "${menu.id}.yml")
        MenuWriter.save(menu, file, backupsFolder)
        menus[menu.id] = menu
        files[menu.id] = file
    }

    fun delete(id: String) {
        val file = files[id]
        if (file != null && file.exists()) {
            backupsFolder.mkdirs()
            Files.copy(
                file.toPath(),
                File(backupsFolder, "$id.deleted.yml").toPath(),
                StandardCopyOption.REPLACE_EXISTING
            )
            Files.delete(file.toPath())
        }
        menus.remove(id)
        files.remove(id)
    }
}

package com.motol.dialogsplus.dialog

import net.kyori.adventure.key.Key

object PauseMenu {
    const val NAMESPACE = "dialogsplus"
    const val CLICK_PREFIX = "pause/"

    val DIALOG_KEY: Key = Key.key(NAMESPACE, "pause_menu")

    fun clickKey(componentId: String): Key = Key.key(NAMESPACE, CLICK_PREFIX + componentId.lowercase())
}

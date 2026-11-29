package com.motol.dialogsplus.model

class Menu {
    var id: String = ""
    var title: String = ""
    var externalTitle: String? = null
    var canCloseWithEscape: Boolean = true
    var body: MutableList<String> = mutableListOf()
    var components: MutableList<MenuComponent> = mutableListOf()
    var permission: String? = null
}

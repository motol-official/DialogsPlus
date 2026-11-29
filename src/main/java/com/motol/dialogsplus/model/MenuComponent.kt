package com.motol.dialogsplus.model

class MenuComponent {
    enum class Type {
        BUTTON,
        TEXT_INPUT,
        BOOLEAN_INPUT,
        NUMBER_INPUT,
        SINGLE_OPTION_INPUT
    }

    var id: String = ""
    var label: String = ""
    var icon: String? = null
    var tooltip: String? = null
    var type: Type? = null
    var placeholder: String? = null
    var permission: String? = null
    var min: Double? = null
    var max: Double? = null
    var step: Double? = null
    var initial: Double? = null
    var options: MutableList<String> = mutableListOf()
    var actions: MutableList<MenuAction> = mutableListOf()

    val isLegacyClose: Boolean
        get() = type == Type.BUTTON &&
                id == "close" &&
                actions.size == 1 &&
                actions[0].type == MenuAction.Type.CLOSE
}

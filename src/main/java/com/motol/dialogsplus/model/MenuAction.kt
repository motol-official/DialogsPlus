package com.motol.dialogsplus.model

class MenuAction {
    enum class Type {
        RUN_COMMAND,
        RUN_COMMAND_AS_CONSOLE,
        OPEN_MENU,
        CLOSE,
        SUGGEST_COMMAND,
        SEND_MESSAGE,
        OPEN_URL
    }

    var type: Type? = null
    var command: String? = null
    var target: String? = null
    var message: String? = null
    var url: String? = null
}

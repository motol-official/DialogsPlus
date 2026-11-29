package com.motol.dialogsplus.editor

import com.motol.dialogsplus.dialog.ActionExecutor
import com.motol.dialogsplus.dialog.DialogBuilder
import com.motol.dialogsplus.model.Menu
import com.motol.dialogsplus.model.MenuAction
import com.motol.dialogsplus.model.MenuComponent
import com.motol.dialogsplus.storage.MenuManager
import io.papermc.paper.dialog.Dialog
import io.papermc.paper.dialog.DialogResponseView
import io.papermc.paper.registry.data.dialog.ActionButton
import io.papermc.paper.registry.data.dialog.DialogBase
import io.papermc.paper.registry.data.dialog.action.DialogAction
import io.papermc.paper.registry.data.dialog.action.DialogActionCallback
import io.papermc.paper.registry.data.dialog.body.DialogBody
import io.papermc.paper.registry.data.dialog.input.DialogInput
import io.papermc.paper.registry.data.dialog.input.SingleOptionDialogInput
import io.papermc.paper.registry.data.dialog.input.TextDialogInput
import io.papermc.paper.registry.data.dialog.type.DialogType
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.event.ClickCallback
import org.bukkit.entity.Player
import java.io.IOException
import java.util.Collections
import kotlin.math.round

private typealias Click = (Player, DialogResponseView) -> Unit

class MenuEditor(
    private val menuManager: MenuManager,
    private val actionExecutor: ActionExecutor
) {
    fun open(player: Player) {
        showMenuList(player, null)
    }

    fun open(player: Player, menuId: String) {
        if (menuManager.getMenu(menuId) == null) {
            showMenuList(player, "Menu not found: $menuId")
        } else {
            showMenu(player, menuId, null)
        }
    }

    private fun showMenuList(p: Player, notice: String?) {
        val body = ArrayList<String>()
        if (notice != null) body.add(notice)
        body.add("Pick a menu to edit. Changes are saved to plugins/DialogsPlus/menus/ immediately.")

        val buttons = ArrayList<ActionButton>()
        for (id in menuManager.allMenus.keys.sorted()) {
            buttons.add(button(id) { pl, _ -> showMenu(pl, id, null) })
        }
        buttons.add(button("+ New menu") { pl, _ -> showNewMenu(pl, null) })
        buttons.add(button("Close") { pl, _ -> pl.closeDialog() })

        show(p, "Dialogs+ Editor", body, emptyList(), buttons, 2)
    }

    private fun showMenu(p: Player, id: String, notice: String?) {
        val menu = menuManager.getMenu(id)
        if (menu == null) {
            showMenuList(p, "Menu not found: $id")
            return
        }

        val body = ArrayList<String>()
        if (notice != null) body.add(notice)
        body.add("Menu: $id   (open with /dialogs $id)")
        body.add("Title: ${menu.title}")
        body.add("External title: ${menu.externalTitle?.takeIf { it.isNotBlank() } ?: "-"}")
        body.add("Permission: ${menu.permission?.takeIf { it.isNotBlank() } ?: "none"}")
        body.add("Close with Escape: ${if (menu.canCloseWithEscape) "yes" else "no"}")
        body.add("Body lines: ${menu.body.size}   Components: ${menu.components.size}")

        val buttons = ArrayList<ActionButton>()
        buttons.add(button("Settings") { pl, _ -> showSettings(pl, menu, null) })
        buttons.add(button("Body text") { pl, _ -> showBody(pl, menu) })
        buttons.add(button("Components (${menu.components.size})") { pl, _ -> showComponents(pl, menu, null) })
        buttons.add(
            button("Preview", "Opens the real menu. Its buttons really run their actions!") { pl, _ ->
                try {
                    pl.showDialog(DialogBuilder.build(menu, pl, actionExecutor::execute))
                } catch (e: Exception) {
                    showMenu(pl, id, "Preview failed: ${e.message}")
                }
            }
        )
        buttons.add(
            button("Delete menu") { pl, _ ->
                showConfirm(
                    pl,
                    "Delete menu",
                    "Really delete '$id'? A copy is kept in plugins/DialogsPlus/backups/.",
                    {
                        try {
                            menuManager.delete(id)
                            showMenuList(pl, "Deleted menu '$id'.")
                        } catch (e: IOException) {
                            showMenu(pl, id, "Delete failed: ${e.message}")
                        }
                    },
                    { showMenu(pl, id, null) }
                )
            }
        )
        buttons.add(button("Back to list") { pl, _ -> showMenuList(pl, null) })

        show(p, "Editing: $id", body, emptyList(), buttons, 2)
    }

    private fun showNewMenu(p: Player, error: String?) {
        val body = ArrayList<String>()
        if (error != null) body.add(error)
        body.add("The ID is the file name and what you type in /dialogs <id>. Letters, numbers, - and _ only.")

        val inputs: List<DialogInput> = listOf(
            text("id", "Menu ID", ""),
            text("title", "Title", "")
        )

        val buttons = listOf(
            button("Create") { pl, v ->
                val id = clean(v.getText("f_id"))
                val title = clean(v.getText("f_title"))
                if (id == null || !id.matches(MENU_ID)) {
                    showNewMenu(pl, "Invalid ID. Use letters, numbers, - and _ only.")
                    return@button
                }
                if (menuManager.getMenu(id) != null) {
                    showNewMenu(pl, "A menu with ID '$id' already exists.")
                    return@button
                }

                val menu = Menu()
                menu.id = id
                menu.title = title ?: id

                val err = save(menu)
                showMenu(pl, id, err ?: "Menu created.")
            },
            button("Cancel") { pl, _ -> showMenuList(pl, null) }
        )

        show(p, "New menu", body, inputs, buttons, 2)
    }

    private fun showSettings(p: Player, menu: Menu, error: String?) {
        val body = ArrayList<String>()
        if (error != null) body.add(error)
        body.add("Leave external title / permission empty to disable them.")

        val inputs: List<DialogInput> = listOf(
            text("title", "Title", menu.title),
            text("external", "External title (optional)", menu.externalTitle),
            text("permission", "Permission to open (optional)", menu.permission),
            DialogInput.bool("f_escape", Component.text("Can close with Escape"))
                .initial(menu.canCloseWithEscape)
                .build()
        )

        val buttons = listOf(
            button("Save") { pl, v ->
                val title = clean(v.getText("f_title"))
                if (title == null) {
                    showSettings(pl, menu, "Title cannot be empty.")
                    return@button
                }
                menu.title = title
                menu.externalTitle = clean(v.getText("f_external"))
                menu.permission = clean(v.getText("f_permission"))
                menu.canCloseWithEscape = v.getBoolean("f_escape") == true
                val err = save(menu)
                showMenu(pl, menu.id, err ?: "Settings saved.")
            },
            button("Cancel") { pl, _ -> showMenu(pl, menu.id, null) }
        )

        show(p, "Settings: ${menu.id}", body, inputs, buttons, 2)
    }

    private fun showBody(p: Player, menu: Menu) {
        val body = listOf("One line per message shown above the inputs. PlaceholderAPI placeholders work.")

        val inputs: List<DialogInput> = listOf(
            multiline("body", "Body text", menu.body)
        )

        val buttons = listOf(
            button("Save") { pl, v ->
                val raw: String? = v.getText("f_body")
                val lines = ArrayList<String>()
                if (!raw.isNullOrBlank()) {
                    lines.addAll(raw.split(Regex("\\R")))
                    while (lines.isNotEmpty() && lines.last().isBlank()) {
                        lines.removeAt(lines.lastIndex)
                    }
                }
                menu.body = lines
                val err = save(menu)
                showMenu(pl, menu.id, err ?: "Body saved.")
            },
            button("Cancel") { pl, _ -> showMenu(pl, menu.id, null) }
        )

        show(p, "Body text: ${menu.id}", body, inputs, buttons, 2)
    }

    private fun showComponents(p: Player, menu: Menu, notice: String?) {
        val body = ArrayList<String>()
        if (notice != null) body.add(notice)
        body.add("Components in the order they appear. Inputs are shown above the buttons.")
        body.add("A Close button is added automatically at the bottom of every menu.")

        val buttons = ArrayList<ActionButton>()
        for ((i, c) in menu.components.withIndex()) {
            val type = c.type?.name ?: "?"
            buttons.add(button("${i + 1}. $type - ${c.id}") { pl, _ -> showComponent(pl, menu, c, null) })
        }
        buttons.add(button("+ Add component") { pl, _ -> showAddComponent(pl, menu, null) })
        buttons.add(button("Back") { pl, _ -> showMenu(pl, menu.id, null) })

        show(p, "Components: ${menu.id}", body, emptyList(), buttons, 1)
    }

    private fun showAddComponent(p: Player, menu: Menu, error: String?) {
        val body = ArrayList<String>()
        if (error != null) body.add(error)
        body.add("ID: letters, numbers and _ only. Use {id} in actions to insert an input's value.")

        val inputs: List<DialogInput> = listOf(
            enumInput("type", "Type", MenuComponent.Type.entries, MenuComponent.Type.BUTTON),
            text("id", "ID", ""),
            text("label", "Label", "")
        )

        val buttons = listOf(
            button("Create") { pl, v ->
                val id = clean(v.getText("f_id"))
                val label = clean(v.getText("f_label"))
                val type = try {
                    MenuComponent.Type.valueOf(v.getText("f_type") ?: "")
                } catch (e: IllegalArgumentException) {
                    showAddComponent(pl, menu, "Pick a type.")
                    return@button
                }
                if (id == null || !id.matches(COMPONENT_ID)) {
                    showAddComponent(pl, menu, "Invalid ID. Use letters, numbers and _ only.")
                    return@button
                }
                if (menu.components.any { it.id == id }) {
                    showAddComponent(pl, menu, "A component with ID '$id' already exists.")
                    return@button
                }

                val c = MenuComponent()
                c.id = id
                c.label = label ?: id
                c.type = type
                if (type == MenuComponent.Type.SINGLE_OPTION_INPUT) {
                    c.options = mutableListOf("Option 1", "Option 2")
                }
                menu.components.add(c)

                val err = save(menu)
                showComponent(pl, menu, c, err ?: "Component created.")
            },
            button("Cancel") { pl, _ -> showComponents(pl, menu, null) }
        )

        show(p, "Add component", body, inputs, buttons, 2)
    }

    private fun showComponent(p: Player, menu: Menu, c: MenuComponent, notice: String?) {
        val type = c.type
        if (type == null) {
            showComponents(p, menu, "Component '${c.id}' has no valid type. Delete it in the YAML file.")
            return
        }

        val body = ArrayList<String>()
        if (notice != null) body.add(notice)
        body.add("Type: ${type.name}  (to change the type, delete and re-add the component)")
        if (type == MenuComponent.Type.BUTTON) {
            body.add("Icon examples: GRASS_BLOCK, player_head:{self}, player_head:Notch, sprite:item/iron_sword")
        } else {
            body.add("Use {${c.id}} in an action's command or message to insert this input's value.")
        }

        val inputs = ArrayList<DialogInput>()
        inputs.add(text("id", "ID (letters, numbers, _)", c.id))
        inputs.add(text("label", "Label", c.label))
        inputs.add(text("permission", "Permission (optional)", c.permission))
        when (type) {
            MenuComponent.Type.BUTTON -> {
                inputs.add(text("icon", "Icon (optional)", c.icon))
                inputs.add(text("tooltip", "Tooltip (optional)", c.tooltip))
            }

            MenuComponent.Type.NUMBER_INPUT -> {
                inputs.add(text("min", "Min (default 0)", fmt(c.min)))
                inputs.add(text("max", "Max (default 100)", fmt(c.max)))
                inputs.add(text("step", "Step (optional)", fmt(c.step)))
                inputs.add(text("initial", "Initial value (optional)", fmt(c.initial)))
            }

            MenuComponent.Type.SINGLE_OPTION_INPUT -> inputs.add(
                multiline("options", "Options (one per line)", c.options)
            )

            else -> {}
        }

        val buttons = ArrayList<ActionButton>()
        buttons.add(
            button("Save") { pl, v ->
                val err = applyComponentFields(menu, c, v)
                if (err != null) {
                    showComponent(pl, menu, c, err)
                    return@button
                }
                val saveErr = save(menu)
                showComponents(pl, menu, saveErr ?: "Component saved.")
            }
        )
        if (type == MenuComponent.Type.BUTTON) {
            buttons.add(
                button("Actions (${c.actions.size})") { pl, v ->
                    val err = applyComponentFields(menu, c, v)
                    if (err != null) {
                        showComponent(pl, menu, c, err)
                        return@button
                    }
                    val saveErr = save(menu)
                    showActions(pl, menu, c, saveErr)
                }
            )
        }
        buttons.add(button("Move up") { pl, v -> moveComponent(pl, menu, c, v, -1) })
        buttons.add(button("Move down") { pl, v -> moveComponent(pl, menu, c, v, 1) })
        buttons.add(
            button("Delete") { pl, _ ->
                showConfirm(
                    pl,
                    "Delete component",
                    "Delete '${c.id}'?",
                    {
                        menu.components.remove(c)
                        val err = save(menu)
                        showComponents(pl, menu, err ?: "Component deleted.")
                    },
                    { showComponent(pl, menu, c, null) }
                )
            }
        )
        buttons.add(button("Back (discard changes)") { pl, _ -> showComponents(pl, menu, null) })

        show(p, "Component: ${c.id}", body, inputs, buttons, 2)
    }

    private fun moveComponent(p: Player, menu: Menu, c: MenuComponent, v: DialogResponseView, delta: Int) {
        val err = applyComponentFields(menu, c, v)
        if (err != null) {
            showComponent(p, menu, c, err)
            return
        }
        move(menu.components, c, delta)
        val saveErr = save(menu)
        showComponent(p, menu, c, saveErr ?: "Moved.")
    }

    private fun applyComponentFields(menu: Menu, c: MenuComponent, v: DialogResponseView): String? {
        val newId = clean(v.getText("f_id"))
        if (newId == null || !newId.matches(COMPONENT_ID)) {
            return "Invalid ID. Use letters, numbers and _ only."
        }
        if (menu.components.any { it !== c && it.id == newId }) {
            return "Another component already uses the ID '$newId'."
        }

        var min: Double? = null
        var max: Double? = null
        var step: Double? = null
        var initial: Double? = null
        var options: MutableList<String>? = null

        if (c.type == MenuComponent.Type.NUMBER_INPUT) {
            try {
                min = parseNumber(v.getText("f_min"))
                max = parseNumber(v.getText("f_max"))
                step = parseNumber(v.getText("f_step"))
                initial = parseNumber(v.getText("f_initial"))
            } catch (e: NumberFormatException) {
                return "Min, Max, Step and Initial must be numbers (or empty)."
            }
            val effMin = min ?: 0.0
            val effMax = max ?: 100.0
            if (effMin >= effMax) return "Min must be lower than Max."
            if (step != null && step <= 0.0) return "Step must be greater than 0."
            if (initial != null && (initial < effMin || initial > effMax)) {
                return "Initial value must be between Min and Max."
            }
        }

        if (c.type == MenuComponent.Type.SINGLE_OPTION_INPUT) {
            val parsed = (v.getText("f_options") ?: "")
                .split(Regex("\\R"))
                .filter { it.isNotBlank() }
                .map { it.trim() }
                .toMutableList()
            if (parsed.isEmpty()) return "Add at least one option."
            options = parsed
        }

        c.id = newId
        c.label = clean(v.getText("f_label")) ?: newId
        c.permission = clean(v.getText("f_permission"))

        when (c.type) {
            MenuComponent.Type.BUTTON -> {
                c.icon = clean(v.getText("f_icon"))
                c.tooltip = clean(v.getText("f_tooltip"))
            }

            MenuComponent.Type.NUMBER_INPUT -> {
                c.min = min
                c.max = max
                c.step = step
                c.initial = initial
            }

            MenuComponent.Type.SINGLE_OPTION_INPUT -> {
                if (options != null) c.options = options
            }

            else -> {}
        }
        return null
    }

    private fun showActions(p: Player, menu: Menu, c: MenuComponent, notice: String?) {
        val body = ArrayList<String>()
        if (notice != null) body.add(notice)
        body.add("Actions run in order when the button is clicked.")

        val buttons = ArrayList<ActionButton>()
        for ((i, a) in c.actions.withIndex()) {
            buttons.add(button("${i + 1}. ${describe(a)}") { pl, _ -> showAction(pl, menu, c, a, null) })
        }
        buttons.add(button("+ Add action") { pl, _ -> showAction(pl, menu, c, null, null) })
        buttons.add(button("Back") { pl, _ -> showComponent(pl, menu, c, null) })

        show(p, "Actions: ${c.id}", body, emptyList(), buttons, 1)
    }

    private fun showAction(p: Player, menu: Menu, c: MenuComponent, existing: MenuAction?, error: String?) {
        val body = ArrayList<String>()
        if (error != null) body.add(error)
        body.add("Fill in the field that matches the type; the others are ignored.")
        body.add("Use {input_id} to insert the value of an input from this menu.")

        val inputs = ArrayList<DialogInput>()
        inputs.add(
            enumInput(
                "type",
                "Action type",
                MenuAction.Type.entries,
                existing?.type ?: MenuAction.Type.RUN_COMMAND
            )
        )
        inputs.add(
            text("command", "Command (RUN_COMMAND, RUN_COMMAND_AS_CONSOLE, SUGGEST_COMMAND)", existing?.command)
        )
        inputs.add(text("target", "Target menu ID (OPEN_MENU)", existing?.target))
        inputs.add(text("message", "Message (SEND_MESSAGE)", existing?.message))
        inputs.add(text("url", "URL (OPEN_URL)", existing?.url))

        val buttons = ArrayList<ActionButton>()
        buttons.add(button("Save") { pl, v -> saveAction(pl, menu, c, existing, v) })
        if (existing != null) {
            buttons.add(
                button("Move up") { pl, _ ->
                    move(c.actions, existing, -1)
                    val err = save(menu)
                    showActions(pl, menu, c, err ?: "Moved.")
                }
            )
            buttons.add(
                button("Move down") { pl, _ ->
                    move(c.actions, existing, 1)
                    val err = save(menu)
                    showActions(pl, menu, c, err ?: "Moved.")
                }
            )
            buttons.add(
                button("Delete") { pl, _ ->
                    c.actions.remove(existing)
                    val err = save(menu)
                    showActions(pl, menu, c, err ?: "Action deleted.")
                }
            )
        }
        buttons.add(button("Back (discard changes)") { pl, _ -> showActions(pl, menu, c, null) })

        show(p, if (existing == null) "New action" else "Edit action", body, inputs, buttons, 2)
    }

    private fun saveAction(p: Player, menu: Menu, c: MenuComponent, existing: MenuAction?, v: DialogResponseView) {
        val type = try {
            MenuAction.Type.valueOf(v.getText("f_type") ?: "")
        } catch (e: IllegalArgumentException) {
            showAction(p, menu, c, existing, "Pick an action type.")
            return
        }

        val command = clean(v.getText("f_command"))
        val target = clean(v.getText("f_target"))
        val message = clean(v.getText("f_message"))
        val url = clean(v.getText("f_url"))

        val problem = when (type) {
            MenuAction.Type.RUN_COMMAND,
            MenuAction.Type.RUN_COMMAND_AS_CONSOLE,
            MenuAction.Type.SUGGEST_COMMAND -> if (command == null) "This action type needs a command." else null

            MenuAction.Type.OPEN_MENU -> if (target == null) "This action type needs a target menu ID." else null

            MenuAction.Type.SEND_MESSAGE -> if (message == null) "This action type needs a message." else null

            MenuAction.Type.OPEN_URL ->
                if (url == null || !(url.startsWith("http://") || url.startsWith("https://"))) {
                    "URL must start with http:// or https://."
                } else {
                    null
                }

            MenuAction.Type.CLOSE -> null
        }
        if (problem != null) {
            showAction(p, menu, c, existing, problem)
            return
        }

        val isCommand = type == MenuAction.Type.RUN_COMMAND ||
                type == MenuAction.Type.RUN_COMMAND_AS_CONSOLE ||
                type == MenuAction.Type.SUGGEST_COMMAND
        val finalCommand = if (type == MenuAction.Type.RUN_COMMAND || type == MenuAction.Type.RUN_COMMAND_AS_CONSOLE) {
            command?.removePrefix("/")
        } else {
            command
        }

        val action = existing ?: MenuAction()
        action.type = type
        action.command = if (isCommand) finalCommand else null
        action.target = if (type == MenuAction.Type.OPEN_MENU) target else null
        action.message = if (type == MenuAction.Type.SEND_MESSAGE) message else null
        action.url = if (type == MenuAction.Type.OPEN_URL) url else null
        if (existing == null) {
            c.actions.add(action)
        }

        val err = save(menu)
        val note = when {
            err != null -> err
            type == MenuAction.Type.OPEN_MENU && menuManager.getMenu(target) == null ->
                "Action saved. Note: menu '$target' doesn't exist (yet)."

            else -> "Action saved."
        }
        showActions(p, menu, c, note)
    }

    private fun describe(a: MenuAction): String {
        val type = a.type ?: return "(invalid action)"
        val raw = when (type) {
            MenuAction.Type.RUN_COMMAND,
            MenuAction.Type.RUN_COMMAND_AS_CONSOLE,
            MenuAction.Type.SUGGEST_COMMAND -> a.command

            MenuAction.Type.OPEN_MENU -> a.target
            MenuAction.Type.SEND_MESSAGE -> a.message
            MenuAction.Type.OPEN_URL -> a.url
            MenuAction.Type.CLOSE -> null
        }
        if (raw == null) return type.name
        val detail = if (raw.length > 36) raw.substring(0, 33) + "..." else raw
        return "${type.name}: $detail"
    }

    private fun showConfirm(p: Player, title: String, message: String, onYes: () -> Unit, onNo: () -> Unit) {
        show(
            p,
            title,
            listOf(message),
            emptyList(),
            listOf(
                button("Yes") { _, _ -> onYes() },
                button("Cancel") { _, _ -> onNo() }
            ),
            2
        )
    }

    private fun save(menu: Menu): String? {
        return try {
            menuManager.save(menu)
            null
        } catch (e: IOException) {
            "Save failed: ${e.message}"
        }
    }

    private fun show(
        player: Player,
        title: String,
        bodyLines: List<String>,
        inputs: List<DialogInput>,
        buttons: List<ActionButton>,
        columns: Int
    ) {
        val body: List<DialogBody> = bodyLines.map { DialogBody.plainMessage(Component.text(it)) }

        val base = DialogBase.builder(Component.text(title))
            .canCloseWithEscape(true)
            .body(body)
            .inputs(inputs)
            .build()

        player.showDialog(
            Dialog.create { factory ->
                factory
                    .empty()
                    .base(base)
                    .type(DialogType.multiAction(buttons).columns(columns).build())
            }
        )
    }

    private fun button(label: String, tooltip: String? = null, click: Click): ActionButton {
        val builder = ActionButton.builder(Component.text(label))
        if (tooltip != null) {
            builder.tooltip(Component.text(tooltip))
        }
        builder.action(
            DialogAction.customClick(
                DialogActionCallback { view, audience ->
                    if (audience is Player) {
                        click(audience, view)
                    }
                },
                ClickCallback.Options.builder().build()
            )
        )
        return builder.build()
    }

    private fun text(key: String, label: String, initial: String?): DialogInput {
        return DialogInput.text("f_$key", Component.text(label))
            .width(TEXT_WIDTH)
            .maxLength(TEXT_MAX)
            .initial(initial ?: "")
            .build()
    }

    private fun multiline(key: String, label: String, lines: List<String>): DialogInput {
        return DialogInput.text("f_$key", Component.text(label))
            .width(TEXT_WIDTH)
            .maxLength(2048)
            .multiline(TextDialogInput.MultilineOptions.create(null, 110))
            .initial(lines.joinToString("\n"))
            .build()
    }

    private fun <E : Enum<E>> enumInput(key: String, label: String, values: List<E>, selected: E): DialogInput {
        val entries = values.map {
            SingleOptionDialogInput.OptionEntry.create(it.name, Component.text(it.name), it == selected)
        }
        return DialogInput.singleOption("f_$key", Component.text(label), entries).build()
    }

    companion object {
        const val PERMISSION: String = "dialogsplus.edit"

        private const val TEXT_WIDTH = 300
        private const val TEXT_MAX = 512
        private val MENU_ID = Regex("[a-zA-Z0-9_-]+")
        private val COMPONENT_ID = Regex("[a-zA-Z0-9_]+")

        private fun <T> move(list: MutableList<T>, item: T, delta: Int) {
            val from = list.indexOf(item)
            val to = from + delta
            if (from < 0 || to < 0 || to >= list.size) return
            Collections.swap(list, from, to)
        }

        private fun parseNumber(s: String?): Double? {
            return clean(s)?.replace(',', '.')?.toDouble()
        }

        private fun fmt(d: Double?): String {
            if (d == null) return ""
            if (d == round(d)) return d.toLong().toString()
            return d.toString()
        }

        private fun clean(s: String?): String? {
            return s?.trim()?.takeIf { it.isNotEmpty() }
        }
    }
}

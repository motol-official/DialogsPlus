package com.motol.dialogsplus.dialog

import com.motol.dialogsplus.model.Menu
import com.motol.dialogsplus.model.MenuAction
import com.motol.dialogsplus.model.MenuComponent
import io.papermc.paper.dialog.Dialog
import io.papermc.paper.dialog.DialogResponseView
import io.papermc.paper.registry.data.dialog.ActionButton
import io.papermc.paper.registry.data.dialog.DialogBase
import io.papermc.paper.registry.data.dialog.action.DialogAction
import io.papermc.paper.registry.data.dialog.action.DialogActionCallback
import io.papermc.paper.registry.data.dialog.body.DialogBody
import io.papermc.paper.registry.data.dialog.input.DialogInput
import io.papermc.paper.registry.data.dialog.input.SingleOptionDialogInput
import io.papermc.paper.registry.data.dialog.type.DialogType
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.event.ClickCallback
import net.kyori.adventure.text.event.ClickEvent
import org.bukkit.entity.Player

typealias ActionRunner = (Player, Menu, MenuComponent, DialogResponseView) -> Unit

object DialogBuilder {
    fun build(menu: Menu, viewer: Player, actionRunner: ActionRunner): Dialog {
        val (base, type) = assemble(menu, viewer) { component ->
            buildButton(component, viewer) { builder ->
                builder.action(
                    DialogAction.customClick(
                        DialogActionCallback { view, audience ->
                            if (audience is Player) {
                                actionRunner(audience, menu, component, view)
                            }
                        },
                        ClickCallback.Options.builder().build()
                    )
                )
            }
        }

        return Dialog.create { factory ->
            factory
                .empty()
                .base(base)
                .type(type)
        }
    }

    fun assemble(
        menu: Menu,
        viewer: Player?,
        makeButton: (MenuComponent) -> ActionButton
    ): Pair<DialogBase, DialogType> {
        val bodyLines = ArrayList<DialogBody>()
        for (line in menu.body) {
            bodyLines.add(DialogBody.plainMessage(TextFormatter.parse(line, viewer)))
        }

        val inputs = ArrayList<DialogInput>()
        val buttons = ArrayList<ActionButton>()

        for (component in menu.components) {
            val permission = component.permission
            if (viewer != null && !permission.isNullOrBlank() && !viewer.hasPermission(permission)) {
                continue
            }

            val type = component.type ?: continue
            val key = "f_${component.id}"
            val label = TextFormatter.parse(component.label, viewer)

            when (type) {
                MenuComponent.Type.TEXT_INPUT -> inputs.add(DialogInput.text(key, label).build())

                MenuComponent.Type.BOOLEAN_INPUT -> inputs.add(DialogInput.bool(key, label).build())

                MenuComponent.Type.SINGLE_OPTION_INPUT -> {
                    val entries = component.options.map {
                        SingleOptionDialogInput.OptionEntry.create(it, TextFormatter.parse(it, viewer), false)
                    }
                    inputs.add(DialogInput.singleOption(key, label, entries).build())
                }

                MenuComponent.Type.NUMBER_INPUT -> {
                    val min = component.min?.toFloat() ?: 0f
                    val max = component.max?.toFloat() ?: 100f
                    val builder = DialogInput.numberRange(key, label, min, max)
                    component.step?.let { builder.step(it.toFloat()) }
                    component.initial?.let { builder.initial(it.toFloat()) }
                    inputs.add(builder.build())
                }

                MenuComponent.Type.BUTTON -> buttons.add(makeButton(component))
            }
        }

        val baseBuilder = DialogBase.builder(TextFormatter.parse(menu.title, viewer))
            .canCloseWithEscape(menu.canCloseWithEscape)
            .body(bodyLines)
            .inputs(inputs)

        val externalTitle = menu.externalTitle
        if (externalTitle != null) {
            baseBuilder.externalTitle(TextFormatter.parse(externalTitle, viewer))
        }

        val base = baseBuilder.build()

        val closeButton = ActionButton.builder(Component.text("Close")).build()
        val dialogType: DialogType = if (buttons.isEmpty()) {
            DialogType.notice(closeButton)
        } else {
            DialogType.multiAction(buttons).exitAction(closeButton).build()
        }

        return Pair(base, dialogType)
    }

    fun buildButton(
        component: MenuComponent,
        viewer: Player?,
        fallbackAction: (ActionButton.Builder) -> Unit
    ): ActionButton {
        var labelComponent: Component = TextFormatter.parse(component.label, viewer)
        val iconComponent = IconParser.toComponent(component.icon, viewer)
        if (iconComponent != null) {
            labelComponent = Component.empty()
                .append(iconComponent)
                .append(Component.space())
                .append(labelComponent)
        }

        val buttonBuilder = ActionButton.builder(labelComponent)

        val tooltip = component.tooltip
        if (tooltip != null) {
            buttonBuilder.tooltip(TextFormatter.parse(tooltip, viewer))
        }

        if (component.actions.size == 1) {
            val single = component.actions[0]
            val url = single.url
            val command = single.command
            if (single.type == MenuAction.Type.OPEN_URL && url != null) {
                buttonBuilder.action(DialogAction.staticAction(ClickEvent.openUrl(url)))
                return buttonBuilder.build()
            }
            if (single.type == MenuAction.Type.SUGGEST_COMMAND && command != null) {
                buttonBuilder.action(DialogAction.staticAction(ClickEvent.suggestCommand(command)))
                return buttonBuilder.build()
            }
        }

        fallbackAction(buttonBuilder)
        return buttonBuilder.build()
    }
}

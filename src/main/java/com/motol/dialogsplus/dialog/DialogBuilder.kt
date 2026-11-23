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
        val bodyLines = ArrayList<DialogBody>()
        for (line in menu.body) {
            bodyLines.add(DialogBody.plainMessage(Component.text(PlaceholderSupport.apply(viewer, line))))
        }

        val inputs = ArrayList<DialogInput>()
        val buttons = ArrayList<ActionButton>()

        for (component in menu.components) {
            val permission = component.permission
            if (!permission.isNullOrBlank() && !viewer.hasPermission(permission)) {
                continue
            }

            val type = component.type ?: continue
            val key = "f_${component.id}"
            val label = Component.text(component.label)

            when (type) {
                MenuComponent.Type.TEXT_INPUT -> inputs.add(DialogInput.text(key, label).build())

                MenuComponent.Type.BOOLEAN_INPUT -> inputs.add(DialogInput.bool(key, label).build())

                MenuComponent.Type.SINGLE_OPTION_INPUT -> {
                    val entries = component.options.map {
                        SingleOptionDialogInput.OptionEntry.create(it, Component.text(it), false)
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

                MenuComponent.Type.BUTTON -> buttons.add(buildButton(menu, component, viewer, actionRunner))
            }
        }

        val baseBuilder = DialogBase.builder(Component.text(PlaceholderSupport.apply(viewer, menu.title)))
            .canCloseWithEscape(menu.canCloseWithEscape)
            .body(bodyLines)
            .inputs(inputs)

        val externalTitle = menu.externalTitle
        if (externalTitle != null) {
            baseBuilder.externalTitle(Component.text(PlaceholderSupport.apply(viewer, externalTitle)))
        }

        val base = baseBuilder.build()

        val closeButton = ActionButton.builder(Component.text("Close")).build()
        val dialogType: DialogType = if (buttons.isEmpty()) {
            DialogType.notice(closeButton)
        } else {
            DialogType.multiAction(buttons).exitAction(closeButton).build()
        }

        return Dialog.create { factory ->
            factory
                .empty()
                .base(base)
                .type(dialogType)
        }
    }

    private fun buildButton(
        menu: Menu,
        component: MenuComponent,
        viewer: Player,
        actionRunner: ActionRunner
    ): ActionButton {
        val label = PlaceholderSupport.apply(viewer, component.label)

        var labelComponent: Component = Component.text(label)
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
            buttonBuilder.tooltip(Component.text(PlaceholderSupport.apply(viewer, tooltip)))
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

        buttonBuilder.action(
            DialogAction.customClick(
                DialogActionCallback { view, audience ->
                    if (audience is Player) {
                        actionRunner(audience, menu, component, view)
                    }
                },
                ClickCallback.Options.builder().build()
            )
        )

        return buttonBuilder.build()
    }
}
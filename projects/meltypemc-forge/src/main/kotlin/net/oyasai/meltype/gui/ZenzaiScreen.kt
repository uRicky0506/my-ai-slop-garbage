package net.oyasai.meltype.gui

import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import net.oyasai.meltype.MeltypeClient
import net.oyasai.meltype.config.MeltypeConfig
import net.oyasai.meltype.conversion.ZenzaiDevice
import net.oyasai.meltype.conversion.ZenzaiModel

class ZenzaiScreen(private val parent: Screen) : Screen(Component.literal("Zenzai")) {
    override fun init() {
        var y = 38
        fun row(label: () -> String, change: () -> Unit) {
            addRenderableWidget(Button.builder(Component.literal(label())) {
                change()
                it.message = Component.literal(label())
            }.bounds(width / 2 - 112, y, 224, 20).build())
            y += 22
        }
        fun flag(on: Boolean) = if (on) "ON" else "OFF"
        with(MeltypeConfig) {
            row({ "Zenzai  " + flag(zenzai.enabled) }) {
                zenzai = zenzai.copy(enabled = !zenzai.enabled)
                MeltypeClient.reloadZenzai()
            }
            row({ "モデル  " + when (zenzai.model) {
                ZenzaiModel.V32 -> "v3.2-xsmall"
                ZenzaiModel.V35 -> "v3.5-xsmall"
                else -> zenzai.model.name
            } }) {
                val models = ZenzaiModel.entries
                zenzai = zenzai.copy(model = models[(zenzai.model.ordinal + 1) % models.size])
                MeltypeClient.reloadZenzai()
            }
            row({ "バックエンド  " + zenzai.backend.name }) {
                val devices = ZenzaiDevice.entries
                zenzai = zenzai.copy(backend = devices[(zenzai.backend.ordinal + 1) % devices.size])
                MeltypeClient.reloadZenzai()
            }
            row({ "カーソル前の文脈  " + flag(zenzai.context) }) {
                zenzai = zenzai.copy(context = !zenzai.context)
            }
            row({ "再接続" }) { MeltypeClient.reloadZenzai() }
            row({ "保存して戻る" }) { onClose() }
        }
    }

    override fun render(extractor: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
        renderBackground(extractor)
        super.render(extractor, mouseX, mouseY, partialTick)
        val status = Component.literal(MeltypeClient.zenzaiStatus())
        extractor.drawString(font, status, (width - font.width(status)) / 2, 19, -1)
        val note = Component.literal(if (MeltypeConfig.useGoogleCgi) "失敗時は読みを Google に送信" else "失敗時はローカル辞書を使用")
        extractor.drawString(font, note, (width - font.width(note)) / 2, 180, -1)
    }

    override fun onClose() {
        MeltypeConfig.save()
        minecraft?.setScreen(parent)
    }
}

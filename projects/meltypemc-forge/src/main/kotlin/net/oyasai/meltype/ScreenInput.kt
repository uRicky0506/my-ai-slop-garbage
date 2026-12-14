package net.oyasai.meltype

import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.font.TextFieldHelper
import net.minecraft.client.gui.components.events.ContainerEventHandler
import net.minecraft.client.gui.screens.ChatScreen
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen
import net.minecraft.client.gui.screens.inventory.BookEditScreen
import net.minecraftforge.fml.util.ObfuscationReflectionHelper
import java.util.function.Supplier

class ScreenInput(val value: String, val cursor: Int, val insert: (String) -> Unit, val owner: Any) {
    constructor(value: String, cursor: Int, insert: (String) -> Unit) : this(value, cursor, insert, insert)
    fun before() = value.take(cursor.coerceIn(0, value.length)).takeLast(128)

    companion object {
        // Forge が開発環境で SRG 名を Mojang 名へ変換する。取得した Field は再利用する。
        private fun field(type: Class<*>, name: String) =
            lazy { ObfuscationReflectionHelper.findField(type, name) }

        private val sign by field(AbstractSignEditScreen::class.java, "f_243993_")
        private val signing by field(BookEditScreen::class.java, "f_98067_")
        private val page by field(BookEditScreen::class.java, "f_98072_")
        private val title by field(BookEditScreen::class.java, "f_98073_")
        private val message by field(TextFieldHelper::class.java, "f_95129_")

        /** Java の追加 MOD からも Kotlin ランタイムのパッケージ名に依存せず作成できる。 */
        @JvmStatic fun custom(owner: Any, value: String, start: Int, commit: java.util.function.Consumer<String>) =
            ScreenInput(value, start, commit::accept, owner)

        private val highlight by field(EditBox::class.java, "f_94102_")

        fun box(box: EditBox): ScreenInput {
            // 選択の向きによらず、置換される範囲の左側だけを文脈に使う。
            val start = minOf(box.cursorPosition, highlight.getInt(box))
            return ScreenInput(box.value, start, box::insertText, box)
        }

        fun of(screen: Screen): ScreenInput? {
            SearchInputs.focused(screen)?.let { return it }
            val helper = when (screen) {
                is AbstractSignEditScreen -> sign.get(screen)
                is BookEditScreen -> (if (signing.getBoolean(screen)) title else page).get(screen)
                else -> {
                    var child = screen.focused
                    var depth = 0
                    while (child is ContainerEventHandler && depth++ < 10) child = child.focused
                    val box = child as? EditBox ?: return null
                    // アドレスや認証用の通常の入力欄は自動で対象にしない。
                    if (screen !is ChatScreen && screen !is AbstractContainerScreen<*> &&
                        !box.message.string.contains("search", true) && !box.message.string.contains("検索") &&
                        !box.javaClass.simpleName.contains("Search", true)) return null
                    if (!box.canConsumeInput()) return null
                    return box(box)
                }
            } as? TextFieldHelper ?: return null
            val value = (message.get(helper) as Supplier<*>).get() as String
            return ScreenInput(value, helper.cursorPos, { text ->
                // 本の描画キャッシュと署名ボタンもバニラの入力処理で更新する。
                for (c in text) screen.charTyped(c, 0)
            }, helper)
        }
    }
}

package net.oyasai.meltype

import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraftforge.registries.ForgeRegistries
import net.oyasai.meltype.config.MeltypeConfig
import org.slf4j.LoggerFactory

/** 検索語を EMI から独立させる AE2 端末。携帯セルなどは対象外。 */
object TerminalSearch : SearchAdapter {
    internal fun matches(id: String) = when (id) {
        "ae2:item_terminal", "ae2:craftingterm", "ae2:wirelessterm",
        "ae2:wirelesscraftingterm", "ae2:patternterm" -> true
        else -> false
    }

    private fun terminal(screen: Screen): Boolean {
        if (screen !is AbstractContainerScreen<*> || !screen.javaClass.name.startsWith("appeng.")) return false
        return matches(ForgeRegistries.MENU_TYPES.getKey(screen.menu.type).toString())
    }

    private val field by lazy {
        try {
            Class.forName("appeng.client.gui.me.common.MEStorageScreen")
                .getDeclaredField("searchField").apply { isAccessible = true }
        } catch (e: ReflectiveOperationException) {
            LoggerFactory.getLogger("MeltypeMC").warn("AE2 search field unavailable", e)
            null
        }
    }

    private val listName by lazy {
        runCatching {
            Class.forName("appeng.integration.abstraction.ItemListMod").getMethod("getShortName")
        }.getOrNull()
    }

    fun independent(screen: Screen) = MeltypeConfig.enabled && terminal(screen) &&
        runCatching { listName?.invoke(null) == "EMI" }.getOrDefault(false)

    private fun box(screen: Screen): EditBox? {
        if (!terminal(screen)) return null
        val f = field ?: return null
        if (!f.declaringClass.isInstance(screen)) return null
        return f.get(screen) as? EditBox
    }

    override fun focused(screen: Screen): ScreenInput? {
        val search = box(screen) ?: return null
        return if (search.canConsumeInput()) ScreenInput.box(search) else null
    }

    // EMI のマウス処理はコンテナにクリックを渡さないため、元の欄にフォーカスが残りうる。
    fun releaseForEmi(screen: Screen) {
        val search = box(screen) ?: return
        if (!search.isFocused) return
        if (screen.focused === search) screen.focused = null
        search.isFocused = false
    }
}

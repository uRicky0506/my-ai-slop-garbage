package net.oyasai.meltype

import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraftforge.fml.ModList
import org.slf4j.LoggerFactory

/** フォーカス中の欄だけを返す。owner には再描画しても同じインスタンスを使う。 */
fun interface SearchAdapter {
    fun focused(screen: Screen): ScreenInput?
}

object SearchInputs {
    internal val builtins = listOf<SearchAdapter>(EmiSearch, TerminalSearch, ConfiguredSearch)
    private val adapters = builtins.toMutableList()

    @JvmStatic fun register(adapter: SearchAdapter) {
        adapters.add(object : SearchAdapter {
            private var failed = false
            override fun focused(screen: Screen): ScreenInput? {
                if (failed) return null
                return try {
                    adapter.focused(screen)
                } catch (e: Exception) {
                    failed = true
                    LoggerFactory.getLogger("MeltypeMC").warn("Search adapter disabled", e)
                    null
                }
            }
        })
    }

    fun focused(screen: Screen): ScreenInput? =
        adapters.firstNotNullOfOrNull { it.focused(screen) }
}

/** EMI は子ウィジェット一覧の外に検索ボックスを保持する。 */
object EmiSearch : SearchAdapter {
    private val logger = LoggerFactory.getLogger("MeltypeMC")
    private val manager by lazy {
        if (ModList.get().isLoaded("emi")) Class.forName("dev.emi.emi.screen.EmiScreenManager") else null
    }
    private val search by lazy { manager?.getField("search") }
    private val disabled by lazy { manager?.getMethod("isDisabled") }
    private var incompatible = false

    override fun focused(screen: Screen): ScreenInput? {
        if (incompatible || (screen !is AbstractContainerScreen<*> &&
                screen.javaClass.name != "dev.emi.emi.screen.RecipeScreen")) return null
        return try {
            val box = search?.get(null) as? EditBox ?: return null
            if (!box.canConsumeInput() || disabled?.invoke(null) != false) null
            else {
                TerminalSearch.releaseForEmi(screen)
                ScreenInput.box(box)
            }
        } catch (e: ReflectiveOperationException) {
            disable(e)
        } catch (e: LinkageError) {
            disable(e)
        }
    }

    private fun disable(error: Throwable): ScreenInput? {
        incompatible = true
        logger.warn("EMI search adapter unavailable", error)
        return null
    }
}

class InputFocus(private val reset: () -> Unit) {
    private var screen: Any? = null
    private var owner: Any? = null

    fun update(nextScreen: Any?, nextOwner: Any?) {
        if (screen === nextScreen && owner === nextOwner) return
        if (owner != null) reset()
        screen = if (nextOwner == null) null else nextScreen
        owner = nextOwner
    }
}

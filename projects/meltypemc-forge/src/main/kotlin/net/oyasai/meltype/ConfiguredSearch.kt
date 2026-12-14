package net.oyasai.meltype

import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.screens.Screen
import net.minecraftforge.fml.ModList
import net.minecraftforge.fml.loading.FMLPaths
import org.slf4j.LoggerFactory
import java.lang.reflect.Field
import java.lang.reflect.Modifier
import java.nio.file.Files

internal object ConfiguredSearch : SearchAdapter {
    private val log = LoggerFactory.getLogger("MeltypeMC")
    private val rules by lazy {
        val path = FMLPaths.CONFIGDIR.get().resolve("meltype/search-fields.txt")
        try {
            if (Files.notExists(path)) null else SearchRules(
                Files.readAllLines(path), Screen::class.java, EditBox::class.java,
                { ModList.get().isLoaded(it) }, { log.warn("search-fields.txt {}", it) }
            )
        } catch (e: Exception) {
            log.warn("Cannot read $path", e)
            null
        }
    }

    override fun focused(screen: Screen): ScreenInput? {
        val field = rules?.find(screen) { it.active && it.visible && it.canConsumeInput() } ?: return null
        return ScreenInput.box(field)
    }
}

internal class SearchRules<T : Any>(
    lines: List<String>, screenType: Class<*>, private val widget: Class<T>,
    loaded: (String) -> Boolean, private val warn: (String) -> Unit
) {
    private val screens = mutableMapOf<Class<*>, MutableList<Rule>>()

    private inner class Rule(val type: Class<*>, val name: String, val label: String) {
        private val field: Field? by lazy {
            try {
                val f = type.getDeclaredField(name)
                when {
                    Modifier.isStatic(f.modifiers) -> reject("static field")
                    !widget.isAssignableFrom(f.type) -> reject("wrong type " + f.type.name)
                    !f.trySetAccessible() -> reject("inaccessible")
                    else -> f
                }
            } catch (e: Exception) {
                reject(e.javaClass.simpleName)
            } catch (e: LinkageError) {
                reject(e.javaClass.simpleName)
            }
        }

        private fun reject(reason: String): Nothing? {
            warn("$label $reason")
            return null
        }

        private var failed = false
        fun read(screen: Any): T? {
            if (failed) return null
            return try {
                widget.cast(field?.get(screen))
            } catch (e: IllegalAccessException) {
                failed = true
                reject(e.javaClass.simpleName)
            }
        }
    }

    init {
        val seen = mutableSetOf<Pair<String, String>>()
        val names = mutableMapOf<String, Class<*>?>()
        for ((i, raw) in lines.withIndex()) {
            val line = raw.removePrefix("\uFEFF").trim()
            if (line.isEmpty() || line.startsWith("#")) continue
            val label = "line ${i + 1} [$line]"
            val parts = line.split(',').map { it.trim() }
            if (parts.size != 3 || parts.any { it.isEmpty() }) {
                warn("$label expected modId,screenClass,field")
                continue
            }
            val (mod, name, field) = parts
            if (!loaded(mod)) {
                warn("$label mod not loaded")
                continue
            }
            if (!seen.add(name to field)) {
                warn("$label duplicate")
                continue
            }
            // 初回の入力先探索時だけ。設定からクラスを初期化しない。
            if (!names.containsKey(name)) names[name] = try {
                Class.forName(name, false, screenType.classLoader)
            } catch (_: Exception) {
                null
            } catch (_: LinkageError) {
                null
            }
            val type = names[name]
            when {
                type == null -> warn("$label screen class unavailable")
                !screenType.isAssignableFrom(type) -> warn("$label not a Screen")
                else -> screens.getOrPut(type) { mutableListOf() }.add(Rule(type, field, label))
            }
        }
    }

    fun find(screen: Any, eligible: (T) -> Boolean): T? =
        screens[screen.javaClass]?.firstNotNullOfOrNull { it.read(screen)?.takeIf(eligible) }
}

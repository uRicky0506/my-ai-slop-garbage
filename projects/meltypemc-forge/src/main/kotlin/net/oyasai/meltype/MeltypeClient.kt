package net.oyasai.meltype

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraftforge.event.TickEvent
import net.minecraft.client.gui.screens.ChatScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen
import net.minecraft.client.gui.screens.inventory.AnvilScreen
import net.minecraft.client.gui.screens.inventory.BookEditScreen
import net.oyasai.meltype.conversion.HybridConverter
import net.oyasai.meltype.conversion.ZenzaiRuntime
import net.oyasai.meltype.conversion.ZenzaiState
import net.oyasai.meltype.config.MeltypeConfig
import net.oyasai.meltype.engine.EnglishDetector
import net.oyasai.meltype.engine.HashSlashMessage
import net.oyasai.meltype.engine.MeltypeSession
import net.oyasai.meltype.engine.RomajiDetector
import net.oyasai.meltype.engine.ScoreEngine
import net.oyasai.meltype.engine.SlashCommandGate
import net.oyasai.meltype.gui.CompositionRenderer
import net.oyasai.meltype.gui.IndicatorLayout
import net.oyasai.meltype.gui.MeltypeConfigScreen
import org.slf4j.LoggerFactory

import net.minecraftforge.api.distmarker.Dist
import net.minecraftforge.client.event.ClientChatEvent
import net.minecraftforge.client.event.ScreenEvent
import net.minecraftforge.common.MinecraftForge
import net.minecraftforge.eventbus.api.SubscribeEvent
import net.minecraftforge.fml.common.Mod
import net.minecraftforge.fml.loading.FMLEnvironment
import net.minecraftforge.fml.loading.FMLPaths

@Mod("meltypemc")
class MeltypeMod {
    init {
        if (FMLEnvironment.dist == Dist.CLIENT) MeltypeClient.initialize()
    }
}

object MeltypeClient {
    private val logger = LoggerFactory.getLogger("MeltypeMC")

    /** 辞書ファイルの場所 */
    private const val ENGLISH_DICTIONARY_RESOURCE = "/dictionaries/english-words.txt"

    lateinit var romajiDetector: RomajiDetector
        private set
    lateinit var englishDetector: EnglishDetector
        private set
    lateinit var scoreEngine: ScoreEngine
        private set
    lateinit var slashCommandGate: SlashCommandGate
        private set
    lateinit var session: MeltypeSession
        private set


    @Volatile private var runtime: ZenzaiRuntime? = null

    fun reloadZenzai() {
        val old = runtime
        runtime = if (MeltypeConfig.zenzai.enabled) ZenzaiRuntime(
            MeltypeConfig.zenzai, FMLPaths.GAMEDIR.get().resolve("meltypemc")
        ) else null
        old?.converter?.close()
    }

    fun zenzaiStatus(): String {
        val active = runtime ?: return "OFF"
        val state = when (active.state) {
            ZenzaiState.DISABLED -> "待機中"
            ZenzaiState.LOADING -> "読込中"
            ZenzaiState.READY -> "準備完了"
            ZenzaiState.ERROR -> "エラー"
            ZenzaiState.RESTARTING -> "再起動中"
        }
        val latency = active.converter.latencyMs?.let { " / $it ms" }.orEmpty()
        return "$state  ${active.detail}$latency"
    }

    private var leftContext: String? = null

    fun initialize() {
        // 1. 各エンジンの初期化
        romajiDetector = RomajiDetector()
        englishDetector = EnglishDetector.loadFromResource(ENGLISH_DICTIONARY_RESOURCE)
        scoreEngine = ScoreEngine(romajiDetector, englishDetector)
        slashCommandGate = SlashCommandGate()

        reloadZenzai()
        Runtime.getRuntime().addShutdownHook(Thread { runtime?.converter?.close() })

        // 2. セッションの構築
        session = MeltypeSession(
            romajiDetector = romajiDetector,
            englishDetector = englishDetector,
            scoreEngine = scoreEngine,
            slashCommandGate = slashCommandGate,
            converter = HybridConverter(zenzai = {
                runtime?.also { it.start() }?.converter
            }),
            before = { leftContext },
            client = { task ->
                val mc = Minecraft.getInstance()
                mc.execute {
                    refresh(mc.screen)
                    task.run()
                }
            }
        )

        MinecraftForge.EVENT_BUS.register(this)
    }

    @SubscribeEvent
    fun chat(event: ClientChatEvent) {
        if (MeltypeConfig.enabled && MeltypeConfig.stripHashBeforeSlash)
            event.message = HashSlashMessage.strip(event.message)
    }

    private val focus = InputFocus {
        leftContext = null
        session.resetForNewScreen()
        slashCommandGate.reset()
    }

    private fun refresh(screen: Screen?): ScreenInput? {
        val input = if (screen != null && MeltypeConfig.enabled) ScreenInput.of(screen) else null
        focus.update(screen, input?.owner)
        return input
    }

    @SubscribeEvent
    fun tick(event: TickEvent.ClientTickEvent) {
        if (event.phase == TickEvent.Phase.END) refresh(Minecraft.getInstance().screen)
    }

    @SubscribeEvent
    fun closing(event: ScreenEvent.Closing) {
        focus.update(null, null)
    }

    private fun settings(screen: Screen) {
        Minecraft.getInstance().setScreen(MeltypeConfigScreen(screen, session.learningStore))
    }

    private fun capture(input: ScreenInput) {
        val options = MeltypeConfig.zenzai
        leftContext = if (options.enabled && options.context) input.before() else null
    }

    private fun press(screen: Screen, input: ScreenInput, key: Int, scan: Int, mods: Int): Boolean {
        if (MeltypeConfig.isOpenSettingsKey(key, mods)) {
            settings(screen)
            return true
        }
        return session.onKeyPressed(key, scan, mods, input.insert)
    }

    // EMI のコンテナ画面だけ先に判定する。未処理の操作は EMI に任せる。
    private fun early(window: Long, action: (Screen, ScreenInput) -> Boolean): Boolean {
        if (!::session.isInitialized || !MeltypeConfig.enabled) return false
        val mc = Minecraft.getInstance()
        val screen = mc.screen as? AbstractContainerScreen<*> ?: return false
        if (mc.overlay != null || mc.window.window != window) return false
        val input = EmiSearch.focused(screen) ?: return false
        focus.update(screen, input.owner)
        capture(input)
        return action(screen, input)
    }

    fun emiKey(window: Long, key: Int, scan: Int, mods: Int) =
        early(window) { screen, input -> press(screen, input, key, scan, mods) }

    fun emiChar(window: Long, code: Int) = Character.isBmpCodePoint(code) &&
        early(window) { _, input -> session.onCharTyped(code.toChar(), "", input.insert) }

    private inline fun handle(event: ScreenEvent, action: (ScreenInput) -> Boolean) {
        try {
            val input = refresh(event.screen) ?: return
            capture(input)
            if (action(input)) event.isCanceled = true
        } catch (e: Exception) {
            logger.error("Meltype input failed", e)
        }
    }

    @SubscribeEvent
    fun key(event: ScreenEvent.KeyPressed.Pre) = handle(event) {
        press(event.screen, it, event.keyCode, event.scanCode, event.modifiers)
    }

    @SubscribeEvent
    fun character(event: ScreenEvent.CharacterTyped.Pre) = handle(event) {
        session.onCharTyped(event.codePoint, if (event.screen is ChatScreen) it.value else "", it.insert)
    }

    @SubscribeEvent
    fun mouse(event: ScreenEvent.MouseButtonPressed.Pre) = handle(event) {
        if (!IndicatorLayout.isClicked(event.screen, event.mouseX, event.mouseY)) return@handle false
        when (event.button) {
            0 -> session.toggleInputMode(it.insert)
            1 -> settings(event.screen)
            else -> return@handle false
        }
        true
    }

    @SubscribeEvent
    fun render(event: ScreenEvent.Render.Post) {
        if (refresh(event.screen) != null)
            CompositionRenderer.render(event.screen, event.guiGraphics, session, event.mouseX, event.mouseY)
    }
}

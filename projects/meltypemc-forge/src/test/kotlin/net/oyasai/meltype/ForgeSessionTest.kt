package net.oyasai.meltype

import net.oyasai.meltype.engine.MeltypeSession
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.util.concurrent.LinkedBlockingQueue

class ForgeSessionTest : MeltypeTestBase() {
    @Test fun discardResultQueuedBeforeScreenClose() {
        val tasks = LinkedBlockingQueue<Runnable>()
        val converter = DelayedConverter()
        val session = MeltypeSession(romajiDetector, englishDetector, scoreEngine, slashGate,
            converter, learningStore = newTempLearningStore(), client = { tasks.add(it) })
        session.toggleInputMode()
        fun convert(raw: String) {
            raw.forEach { session.onCharTyped(it, "") {} }
            session.onKeyPressed(32, 0, 0) {}
        }
        convert("kyou")
        converter.pending.last().complete(listOf("今日"))
        assertFalse(session.candidates.contains("今日"))
        session.resetForNewScreen()
        convert("ashita")
        tasks.remove().run()
        assertFalse(session.candidates.contains("今日"))
        converter.pending.last().complete(listOf("明日"))
        tasks.remove().run()
        assertEquals("明日", session.candidates.first())
    }

    @Test fun cursorContext() {
        assertEquals("川に架かる", ScreenInput("川に架かる後", 5) {}.before())
        assertEquals("あ".repeat(128), ScreenInput("あ".repeat(200), 180) {}.before())
    }
}

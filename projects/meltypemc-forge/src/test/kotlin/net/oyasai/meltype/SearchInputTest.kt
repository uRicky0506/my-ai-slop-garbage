package net.oyasai.meltype

import net.oyasai.meltype.engine.MeltypeSession
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.util.concurrent.LinkedBlockingQueue

class SearchInputTest : MeltypeTestBase() {
    @Test fun sameFieldKeepsCompositionButNewScreenAndBlurReset() {
        var resets = 0
        val focus = InputFocus { resets++ }
        val field = Any()
        val screen = Any()
        focus.update(screen, field)
        focus.update(screen, field)
        assertEquals(0, resets)
        focus.update(Any(), field)
        assertEquals(1, resets)
        focus.update(null, null)
        focus.update(null, null)
        assertEquals(2, resets)
    }

    @Test fun configuredFieldReplacementRejectsLateResult() {
        val queue = LinkedBlockingQueue<Runnable>()
        val converter = DelayedConverter()
        val session = MeltypeSession(romajiDetector, englishDetector, scoreEngine, slashGate,
            converter, learningStore = newTempLearningStore(), client = { queue.add(it) })
        session.toggleInputMode()
        val focus = InputFocus { session.resetForNewScreen() }
        val view = SearchRulesTest.View()
        val rules = SearchRules(listOf("demo,${view.javaClass.name},first"), view.javaClass,
            SearchRulesTest.Box::class.java, { true }, { fail<Unit>(it) })
        fun refresh() = focus.update(view, rules.find(view) { it.focused })
        view.first.focused = true
        refresh()
        "hashi".forEach { session.onCharTyped(it, "") {} }
        session.onKeyPressed(32, 0, 0) {}
        val pending = converter.pending.last()
        view.first = SearchRulesTest.Derived().apply { focused = true }
        refresh()
        pending.complete(listOf("橋"))
        while (queue.isNotEmpty()) queue.remove().run()
        assertFalse(session.isComposing)
        assertFalse(session.hasCandidates)
    }

    @Test fun switchingFieldsDiscardsDelayedCandidateAndDigitSuppression() {
        val tasks = LinkedBlockingQueue<Runnable>()
        val converter = DelayedConverter()
        val session = MeltypeSession(romajiDetector, englishDetector, scoreEngine, slashGate,
            converter, learningStore = newTempLearningStore(), client = { tasks.add(it) })
        session.toggleInputMode()
        val focus = InputFocus { session.resetForNewScreen() }
        val screen = Any()
        fun compose(word: String) {
            focus.update(screen, Any())
            word.forEach { session.onCharTyped(it, "") {} }
            session.onKeyPressed(32, 0, 0) {}
        }
        compose("hashi")
        val stale = converter.pending.last()
        compose("tetsu")
        converter.pending.last().complete(listOf("鉄"))
        stale.complete(listOf("橋"))
        while (tasks.isNotEmpty()) tasks.remove().run()
        assertEquals("鉄", session.candidates.first())
        assertFalse("橋" in session.candidates)
        var inserted = ""
        session.onKeyPressed(49, 0, 0) { inserted += it }
        assertEquals("鉄", inserted)
        focus.update(screen, Any())
        assertFalse(session.onCharTyped('1', "") {})
    }
}

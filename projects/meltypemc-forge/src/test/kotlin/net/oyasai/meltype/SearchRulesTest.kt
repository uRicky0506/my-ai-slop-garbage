package net.oyasai.meltype

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class SearchRulesTest {
    open class Box(var focused: Boolean = false)
    class Derived : Box()
    open class View {
        var first = Derived()
        val second = Box()
        val wrong = 1
        companion object { @JvmField val shared = Box() }
    }
    class Other : View()
    private val prefix = "demo,${View::class.java.name},"
    private val warnings = mutableListOf<String>()
    private fun rules(vararg lines: String) = SearchRules(lines.toList(), View::class.java,
        Box::class.java, { it == "demo" }, { warnings.add(it) })

    @Test fun exactScreenAndCurrentWidget() {
        val r = rules("# comment", "", prefix+"first", prefix+"second")
        val v = View()
        assertNull(r.find(v) { it.focused })
        v.second.focused = true
        assertSame(v.second, r.find(v) { it.focused })
        v.first = Derived().apply { focused = true }
        assertSame(v.first, r.find(v) { it.focused })
        assertNull(r.find(Other()) { true })
        assertTrue(warnings.isEmpty())
    }

    @Test fun invalidAndAbsentRulesWarnOnlyOnce() {
        val r = rules("bad", "none,missing,field", "demo,missing,field", "demo,java.lang.String,x",
            prefix+"wrong", prefix+"shared", prefix+"unknown", prefix+"first", prefix+"first")
        assertEquals(5, warnings.size)
        val v = View()
        repeat(3) { assertSame(v.first, r.find(v) { true }) }
        assertEquals(8, warnings.size)
        for (reason in listOf("duplicate","mod not loaded","wrong type","NoSuchFieldException","static field"))
            assertTrue(warnings.any { reason in it })
    }

    @Test fun dedicatedBeforeConfigured() {
        assertEquals(listOf(EmiSearch, TerminalSearch, ConfiguredSearch), SearchInputs.builtins)
    }
}

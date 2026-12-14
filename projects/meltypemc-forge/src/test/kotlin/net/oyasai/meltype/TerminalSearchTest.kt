package net.oyasai.meltype

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class TerminalSearchTest {
    @Test fun onlyRequestedMenus() {
        assertTrue(TerminalSearch.matches("ae2:item_terminal"))
        assertTrue(TerminalSearch.matches("ae2:craftingterm"))
        assertFalse(TerminalSearch.matches("ae2:wireless_terminal"))
        assertTrue(TerminalSearch.matches("ae2:wirelessterm"))
        assertTrue(TerminalSearch.matches("ae2:wirelesscraftingterm"))
        assertTrue(TerminalSearch.matches("ae2:patternterm"))
        assertFalse(TerminalSearch.matches("ae2:portable_item_cell"))
        assertFalse(TerminalSearch.matches("ae2:portable_fluid_cell"))
        assertFalse(TerminalSearch.matches("other:patternterm"))
        assertFalse(TerminalSearch.matches("other:item_terminal"))
    }
}

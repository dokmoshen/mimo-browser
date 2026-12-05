package app.mimo.browser.web

import org.junit.Assert.assertEquals
import org.junit.Test

class FindStateTest {

    @Test
    fun advancesForwardWithWrap() {
        val state = FindState(total = 3, ordinal = 1)
        assertEquals(2, state.advance(forward = true).ordinal)
        assertEquals(0, state.advance(forward = true).advance(forward = true).ordinal)
    }

    @Test
    fun advancesBackwardWithWrap() {
        val state = FindState(total = 3, ordinal = 0)
        assertEquals(2, state.advance(forward = false).ordinal)
        assertEquals(1, state.advance(forward = false).advance(forward = false).ordinal)
    }

    @Test
    fun staysAtZeroForZeroOrOneMatch() {
        assertEquals(0, FindState(total = 0, ordinal = 0).advance(true).ordinal)
        assertEquals(0, FindState(total = 1, ordinal = 0).advance(false).ordinal)
    }

    @Test
    fun advanceKeepsStateImmutable() {
        val state = FindState(total = 5, ordinal = 2, searching = false)
        val next = state.advance(forward = true)
        assertEquals(2, state.ordinal)
        assertEquals(3, next.ordinal)
        assertEquals(5, next.total)
    }

    @Test
    fun advancePreservesSearchingFlag() {
        val state = FindState(total = 4, ordinal = 0, searching = true)
        assertEquals(true, state.advance(forward = true).searching)
    }
}

package com.imi.smartedge.sidebar.panel

import org.junit.Assert.assertEquals
import org.junit.Test

class DelimitedListTest {

    private fun roundTrip(items: List<String>): List<String> {
        val stored = items.joinToString(DelimitedList.DELIMITER) { DelimitedList.encode(it) }
        return DelimitedList.split(stored).map { DelimitedList.decode(it) }
    }

    @Test fun plainItemsRoundTrip() {
        val items = listOf("com.a.b", "com.c.d")
        assertEquals(items, roundTrip(items))
    }

    @Test fun commaInsideItemSurvives() {
        val items = listOf("intent:#Intent;i.tags=a,b,c;end", "com.x")
        assertEquals(items, roundTrip(items))
    }

    @Test fun backslashInsideItemSurvives() {
        val items = listOf("a\\b", "c\\,d", "e\\")
        assertEquals(items, roundTrip(items))
    }

    @Test fun encodeEscapesBothReservedBytes() {
        assertEquals("a\\,b\\\\c", DelimitedList.encode("a,b\\c"))
    }

    @Test fun splitOnlyBreaksOnUnescapedCommas() {
        assertEquals(listOf("a\\,b", "c"), DelimitedList.split("a\\,b,c"))
    }

    @Test fun splitOfBlankGivesOneEmptyToken() {
        assertEquals(listOf(""), DelimitedList.split(""))
    }
}

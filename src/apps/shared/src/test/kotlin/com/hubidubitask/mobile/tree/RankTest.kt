package com.hubidubitask.mobile.tree

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RankTest {

    private fun assertBetween(before: String?, after: String?) {
        val key = Rank.between(before, after)
        assertTrue("$key is not a rank", Rank.valid(key))
        if (before != null) assertTrue("$key is not after $before", before < key)
        if (after != null) assertTrue("$key is not before $after", key < after)
    }

    @Test
    fun `a key fits with no bound on either side`() {
        assertBetween(null, null)
        assertBetween("V", null)
        assertBetween(null, "V")
    }

    @Test
    fun `a key fits between neighbouring digits`() {
        assertBetween("V", "W")
        assertBetween("0V", "1")
        assertBetween("z", null)
        assertBetween(null, "1")
        assertBetween(null, "01")
    }

    @Test
    fun `a key fits between keys that differ only in length`() {
        assertBetween("A", "A1")
        assertBetween("A", "A01")
        assertBetween("A1", "A1V")
        assertBetween("A1", "A2")
    }

    @Test
    fun `a thousand inserts at the front stay in order`() {
        var first = Rank.between(null, null)
        repeat(1000) {
            val next = Rank.between(null, first)
            assertTrue(next < first)
            first = next
        }
    }

    @Test
    fun `a thousand inserts at the back stay in order`() {
        var last = Rank.between(null, null)
        repeat(1000) {
            val next = Rank.between(last, null)
            assertTrue(next > last)
            last = next
        }
    }

    @Test
    fun `a thousand inserts into the same gap stay in order`() {
        val low = "A"
        var high = "B"
        repeat(1000) {
            val next = Rank.between(low, high)
            assertTrue(low < next && next < high)
            high = next
        }
    }

    @Test
    fun `alternating inserts into a shrinking gap stay in order`() {
        val keys = mutableListOf(Rank.between(null, null))
        val random = java.util.Random(7)
        repeat(1000) {
            val at = random.nextInt(keys.size + 1)
            keys.add(at, Rank.between(keys.getOrNull(at - 1), keys.getOrNull(at)))
        }
        assertEquals(keys.sorted(), keys)
        assertEquals(keys.size, keys.toSet().size)
    }

    @Test
    fun `a sequence is sorted, has no repeats and leaves room at both ends`() {
        for (n in listOf(1, 2, 5, 61, 62, 500, 5000)) {
            val keys = Rank.sequence(n)
            assertEquals(n, keys.size)
            assertEquals(keys.sorted(), keys)
            assertEquals(n, keys.toSet().size)
            assertTrue(keys.all { Rank.valid(it) })
            assertBetween(null, keys.first())
            assertBetween(keys.last(), null)
        }
        assertEquals(emptyList<String>(), Rank.sequence(0))
    }

    @Test
    fun `only keys this writes are valid`() {
        assertTrue(Rank.valid("V"))
        assertFalse(Rank.valid(null))
        assertFalse(Rank.valid(""))
        assertFalse(Rank.valid("V0"))
        assertFalse(Rank.valid("a-b"))
        assertFalse(Rank.valid("3 "))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `keys out of order are refused`() {
        Rank.between("W", "V")
    }
}

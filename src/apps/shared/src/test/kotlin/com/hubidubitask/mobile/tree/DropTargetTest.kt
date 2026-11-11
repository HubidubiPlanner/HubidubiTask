package com.hubidubitask.mobile.tree

import com.hubidubitask.mobile.tree.DropTarget.Slot
import com.hubidubitask.mobile.tree.DropTarget.Target
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DropTargetTest {

    // House: a heading and two items; Empty: a heading alone; then the loose
    // items under their label. Rows are 50 tall with a 10 gap between groups.
    private val slots = listOf(
        Slot("p_house", null, 0f, 50f),
        Slot("p_house", 0, 50f, 100f),
        Slot("p_house", 1, 100f, 150f),
        Slot("p_empty", null, 160f, 210f),
        Slot(null, null, 220f, 270f),
        Slot(null, 0, 270f, 320f),
    )

    @Test
    fun `the top half of a row means before it`() {
        assertEquals(Target("p_house", 1, 100f), DropTarget.at(slots, 110f))
    }

    @Test
    fun `the bottom half of a row means after it`() {
        assertEquals(Target("p_house", 2, 150f), DropTarget.at(slots, 140f))
    }

    @Test
    fun `a project's heading means first in that project`() {
        assertEquals(Target("p_house", 0, 50f), DropTarget.at(slots, 20f))
    }

    @Test
    fun `an empty project takes an item on its heading`() {
        assertEquals(Target("p_empty", 0, 210f), DropTarget.at(slots, 180f))
    }

    @Test
    fun `the label over the loose items means first among them`() {
        assertEquals(Target(null, 0, 270f), DropTarget.at(slots, 230f))
        assertEquals(Target(null, 1, 320f), DropTarget.at(slots, 310f))
    }

    @Test
    fun `above every row the first one decides`() {
        assertEquals(Target("p_house", 0, 50f), DropTarget.at(slots, -40f))
    }

    @Test
    fun `below every row the last one decides`() {
        assertEquals(Target(null, 1, 320f), DropTarget.at(slots, 900f))
    }

    @Test
    fun `in the gap between groups the nearer row decides`() {
        assertEquals(Target("p_house", 2, 150f), DropTarget.at(slots, 152f))
        assertEquals(Target("p_empty", 0, 210f), DropTarget.at(slots, 158f))
    }

    @Test
    fun `with no rows there is nowhere to drop`() {
        assertNull(DropTarget.at(emptyList(), 10f))
    }
}

package com.hubidubitask.mobile.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hubidubitask.mobile.tree.DropTarget
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The phone's hold-to-drag on a real touch screen: the same pieces the
 * Projects view is built from, on two groups of rows.
 */
@RunWith(AndroidJUnit4::class)
class ReorderUiTest {

    @get:Rule
    val compose = createComposeRule()

    private val held = mutableListOf<String>()
    private val dropped = mutableListOf<Pair<String, DropTarget.Target>>()
    private val tapped = mutableListOf<String>()

    // Group A: its name, then a1, a2, a3. Group B: its name, then b1.
    private val groups = listOf("A" to listOf("a1", "a2", "a3"), "B" to listOf("b1"))

    @Before
    fun show() {
        compose.setContent {
            HubidubiTaskTheme {
                val reorder = remember { ReorderState() }
                reorder.places = buildMap {
                    groups.forEach { (g, items) ->
                        put(ReorderState.heading(g), ReorderState.Place(g, null))
                        items.forEachIndexed { i, id -> put(id, ReorderState.Place(g, i)) }
                    }
                }
                val list = rememberLazyListState()
                ReorderAutoScroll(reorder, list)
                Box(Modifier.fillMaxSize().holdToDrag(reorder,
                    onHold = { held += it }, onDrop = { id, t -> dropped += id to t })) {
                    LazyColumn(state = list) {
                        groups.forEach { (g, items) ->
                            item(key = g) {
                                CardGroup {
                                    ListRow(onClick = {}, modifier = Modifier.slot(reorder, ReorderState.heading(g))) {
                                        Text("Group $g")
                                    }
                                    items.forEach { id ->
                                        ListRow(onClick = { tapped += id },
                                            modifier = Modifier.slot(reorder, id)) { Text("Item $id") }
                                    }
                                }
                            }
                        }
                    }
                    ReorderOverlay(reorder) { id -> ListRow(onClick = {}) { Text("Held $id") } }
                }
            }
        }
    }

    private fun drag(from: String, to: String, below: Boolean, holdMillis: Long = 1_000) {
        val src = compose.onNodeWithText(from).fetchSemanticsNode().boundsInRoot
        val dst = compose.onNodeWithText(to).fetchSemanticsNode().boundsInRoot
        // The finder gives the whole row: aim into its lower or upper quarter.
        val y = (if (below) dst.bottom - dst.height / 4 else dst.top + dst.height / 4) - src.top
        compose.onNodeWithText(from).performTouchInput {
            down(center)
            advanceEventTime(holdMillis)
            for (i in 1..10) moveTo(Offset(center.x, center.y + (y - center.y) * i / 10), delayMillis = 16)
            up()
        }
        compose.waitForIdle()
    }

    @Test
    fun holdingWithoutMovingIsALongPress() {
        compose.onNodeWithText("Item a2").performTouchInput { longClick() }
        compose.waitForIdle()
        assertEquals(listOf("a2"), held)
        assertEquals(emptyList<Any>(), dropped)
        assertEquals(emptyList<String>(), tapped)
    }

    @Test
    fun holdingAndMovingDropsBelowTheRowLetGoOn() {
        drag("Item a1", "Item a3", below = true)
        assertEquals(emptyList<String>(), held)
        assertEquals(listOf("a1" to ("A" to 3)), dropped.map { (id, t) -> id to (t.group to t.index) })
    }

    @Test
    fun holdingAndMovingDropsAboveTheRowLetGoOn() {
        drag("Item a3", "Item a1", below = false)
        assertEquals(listOf("a3" to ("A" to 0)), dropped.map { (id, t) -> id to (t.group to t.index) })
    }

    @Test
    fun droppingOnAGroupsNamePutsItFirstThere() {
        drag("Item a2", "Group B", below = false)
        assertEquals(listOf("a2" to ("B" to 0)), dropped.map { (id, t) -> id to (t.group to t.index) })
    }

    @Test
    fun aSwipeWithoutAHoldDoesNothing() {
        drag("Item a1", "Item a3", below = true, holdMillis = 0)
        assertEquals(emptyList<String>(), held)
        assertEquals(emptyList<Any>(), dropped)
    }

    @Test
    fun aTapIsStillATap() {
        compose.onNodeWithText("Item a2").performClick()
        compose.waitForIdle()
        assertEquals(listOf("a2"), tapped)
        assertEquals(emptyList<String>(), held)
    }

    @Test
    fun aHeldRowDoesNotTapWhenLetGo() {
        drag("Item b1", "Item b1", below = true)
        assertEquals(emptyList<String>(), tapped)
    }
}

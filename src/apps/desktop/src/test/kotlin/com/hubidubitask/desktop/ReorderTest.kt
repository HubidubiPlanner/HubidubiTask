package com.hubidubitask.desktop

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import com.hubidubitask.core.EntityRecord
import com.hubidubitask.core.nowUtc
import com.hubidubitask.desktop.ui.HubidubiTaskViewModel
import com.hubidubitask.mobile.tree.ProjectTree
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Holding an item in Projects and moving it drags it to where it is let go;
 * holding it still opens its menu, as a long press always did.
 */
@OptIn(ExperimentalTestApi::class)
class ReorderTest {

    private fun store() = Store(Files.createTempDirectory("hubi").toFile()).apply {
        put(EntityRecord("p_house", "project", nowUtc(), mapOf("title" to "House")))
        put(EntityRecord("p_work", "project", nowUtc(), mapOf("title" to "Work")))
        // House shows: Roof quote (a note), Call roofer, Paint fence.
        put(EntityRecord("t_paint", "next_action", nowUtc(), mapOf("text" to "Paint fence", "parent" to "p_house")))
        put(EntityRecord("t_call", "next_action", nowUtc(), mapOf("text" to "Call roofer", "parent" to "p_house")))
        put(EntityRecord("n_quote", "note", nowUtc(), mapOf("title" to "Roof quote", "parent" to "p_house")))
        put(EntityRecord("t_mail", "next_action", nowUtc(), mapOf("text" to "Answer mail", "parent" to "p_work")))
        put(EntityRecord("t_milk", "next_action", nowUtc(), mapOf("text" to "Buy milk")))
    }

    private fun order(store: Store, group: String?) =
        ProjectTree.groups(store.all())[group].orEmpty().map { it.id }

    /** The Projects view on [store], with [open] projects opened by a tap on their names. */
    private fun ComposeUiTest.projects(store: Store, vararg open: String): HubidubiTaskViewModel {
        val vm = HubidubiTaskViewModel(store, PeerServer(store, "Test Mac") {})
        waitUntil(timeoutMillis = 10_000) { vm.state.value.projects.size == 2 }
        setContent { App(vm, "projects", dark = false) }
        open.forEach { onNodeWithText(it).performClick() }
        waitForIdle()
        return vm
    }

    /**
     * Press on [from], hold for [holdMillis], then move in steps to just above
     * or just below [to] and let go.
     */
    private fun ComposeUiTest.drag(from: String, to: String, below: Boolean, holdMillis: Long = 1_000) {
        val src = onNodeWithText(from).fetchSemanticsNode().boundsInRoot
        val dst = onNodeWithText(to).fetchSemanticsNode().boundsInRoot
        // The finder gives the whole row: aim into its lower or upper quarter.
        val y = (if (below) dst.bottom - dst.height / 4 else dst.top + dst.height / 4) - src.top
        onNodeWithText(from).performTouchInput {
            down(center)
            advanceEventTime(holdMillis)
            val steps = 10
            for (i in 1..steps) {
                moveTo(Offset(center.x, center.y + (y - center.y) * i / steps), delayMillis = 16)
            }
            up()
        }
        waitForIdle()
    }

    @Test
    fun `holding an item still opens its menu and moves nothing`() = runComposeUiTest {
        val store = store()
        projects(store, "House")
        val before = store.all().toSet()

        onNodeWithText("Call roofer").performTouchInput { longClick() }
        waitForIdle()

        onNodeWithText("Move to a project").assertExists()
        assertEquals(before, store.all().toSet())
    }

    @Test
    fun `an item dragged below another lands there and the rest keep their order`() = runComposeUiTest {
        val store = store()
        projects(store, "House")
        assertEquals(listOf("n_quote", "t_call", "t_paint"), order(store, "p_house"))

        drag("Roof quote", "Paint fence", below = true)

        waitUntil(timeoutMillis = 5_000) { order(store, "p_house") == listOf("t_call", "t_paint", "n_quote") }
        onAllNodesWithText("Move to a project").assertCountEquals0()
    }

    @Test
    fun `the held item follows the finger and nothing is written until it is let go`() = runComposeUiTest {
        val store = store()
        projects(store, "House")
        val before = store.all().toSet()
        val src = onNodeWithText("Roof quote").fetchSemanticsNode().boundsInRoot
        val dst = onNodeWithText("Paint fence").fetchSemanticsNode().boundsInRoot

        onNodeWithText("Roof quote").performTouchInput {
            down(center)
            advanceEventTime(1_000)
            for (i in 1..10) moveBy(Offset(0f, (dst.bottom - dst.height / 4 - src.center.y) / 10), delayMillis = 16)
        }
        waitForIdle()
        // The row stays where it was, dimmed, and a raised copy is under the finger.
        assertEquals(2, onAllNodesWithText("Roof quote").fetchSemanticsNodes().size)
        assertEquals(before, store.all().toSet())
        shot("reorder-dragging")

        onAllNodesWithText("Roof quote")[0].performTouchInput { up() }
        waitUntil(timeoutMillis = 5_000) { order(store, "p_house") == listOf("t_call", "t_paint", "n_quote") }
        assertEquals(1, onAllNodesWithText("Roof quote").fetchSemanticsNodes().size)
    }

    /** With REVIEW_SHOTS set, the screen is also saved there as a PNG, to be looked at. */
    private fun ComposeUiTest.shot(name: String) {
        val dir = File(System.getenv("REVIEW_SHOTS") ?: return).apply { mkdirs() }
        val roots = onAllNodes(isRoot())
        val image = roots[roots.fetchSemanticsNodes().size - 1].captureToImage()
        ImageIO.write(image.toAwtImage(), "png", File(dir, "$name.png"))
    }

    @Test
    fun `an item dragged above another lands there`() = runComposeUiTest {
        val store = store()
        projects(store, "House")

        drag("Paint fence", "Roof quote", below = false)

        waitUntil(timeoutMillis = 5_000) { order(store, "p_house") == listOf("t_paint", "n_quote", "t_call") }
    }

    @Test
    fun `an item dragged into another open project is filed there`() = runComposeUiTest {
        val store = store()
        projects(store, "House", "Work")

        drag("Call roofer", "Answer mail", below = true)

        waitUntil(timeoutMillis = 5_000) { store.get("t_call")?.fields?.get("parent") == "p_work" }
        assertEquals(listOf("t_mail", "t_call"), order(store, "p_work"))
        assertEquals(listOf("n_quote", "t_paint"), order(store, "p_house"))
    }

    @Test
    fun `an item dropped on a closed project's name goes first in it`() = runComposeUiTest {
        val store = store()
        projects(store, "House")

        drag("Call roofer", "Work", below = false)

        waitUntil(timeoutMillis = 5_000) { store.get("t_call")?.fields?.get("parent") == "p_work" }
        assertEquals(listOf("t_call", "t_mail"), order(store, "p_work"))
    }

    @Test
    fun `an item dragged among the loose ones leaves its project`() = runComposeUiTest {
        val store = store()
        projects(store, "House")

        drag("Paint fence", "Buy milk", below = true)

        waitUntil(timeoutMillis = 5_000) { order(store, null) == listOf("t_milk", "t_paint") }
        assertNull(store.get("t_paint")?.fields?.get("parent"))
    }

    @Test
    fun `a quick swipe without a hold moves nothing`() = runComposeUiTest {
        val store = store()
        projects(store, "House")
        val before = store.all().toSet()

        drag("Roof quote", "Paint fence", below = true, holdMillis = 0)

        assertEquals(before, store.all().toSet())
        onAllNodesWithText("Move to a project").assertCountEquals0()
    }

    @Test
    fun `a tap still opens the item`() = runComposeUiTest {
        val store = store()
        projects(store, "House")

        onNodeWithText("Call roofer").performClick()
        waitForIdle()

        // The row and the sheet's title.
        assertTrue(onAllNodesWithText("Call roofer").fetchSemanticsNodes().size >= 2)
        assertTrue(store.all().none { it.fields.containsKey("rank") })
    }

    @Test
    fun `holding a project's name still opens its menu`() = runComposeUiTest {
        val store = store()
        projects(store)

        onNodeWithText("House").performTouchInput { longClick() }
        waitForIdle()

        onNodeWithText("Rename").assertExists()
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteractionCollection.assertCountEquals0() {
        assertEquals(0, fetchSemanticsNodes().size)
    }
}

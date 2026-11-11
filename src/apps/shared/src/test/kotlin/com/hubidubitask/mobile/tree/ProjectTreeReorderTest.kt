package com.hubidubitask.mobile.tree

import com.hubidubitask.core.EntityRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProjectTreeReorderTest {

    private fun project(id: String, title: String) =
        EntityRecord(id, "project", "2026-09-20T10:00:00Z", mapOf("title" to title))

    private fun task(id: String, text: String, parent: String? = null,
                     project: String? = null, rank: String? = null) =
        EntityRecord(id, "next_action", "2026-09-20T10:00:00Z",
            buildMap {
                put("text", text); put("done", "false")
                if (parent != null) put("parent", parent)
                if (project != null) put("project", project)
                if (rank != null) put("rank", rank)
            })

    private fun note(id: String, title: String, parent: String? = null, rank: String? = null) =
        EntityRecord(id, "note", "2026-09-20T10:00:00Z",
            buildMap {
                put("title", title)
                if (parent != null) put("parent", parent)
                if (rank != null) put("rank", rank)
            })

    /** [records] with [writes] stored over them, as the apps do. */
    private fun apply(records: List<EntityRecord>, writes: List<EntityRecord>): List<EntityRecord> {
        val byId = writes.associateBy { it.id }
        return records.map { byId[it.id] ?: it }
    }

    private fun order(records: List<EntityRecord>, group: String?) =
        ProjectTree.groups(records)[group].orEmpty().map { it.id }

    // House, shown as: n_quote (note first), t_call, t_paint, t_roof.
    private val house = listOf(
        project("p_house", "House"),
        project("p_work", "Work"),
        task("t_paint", "paint fence", parent = "p_house"),
        task("t_call", "call roofer", parent = "p_house"),
        note("n_quote", "Roof quote", parent = "p_house"),
        task("t_roof", "roof", parent = "p_house"),
        task("t_mail", "answer mail", parent = "p_work"),
        task("t_loose", "buy milk"),
        note("n_loose", "Ideas"),
    )

    @Test
    fun `a project nobody arranged reads notes first, then by name`() {
        assertEquals(listOf("n_quote", "t_call", "t_paint", "t_roof"), order(house, "p_house"))
    }

    @Test
    fun `items placed by hand come before the rest, in their order`() {
        val records = listOf(
            project("p", "P"),
            note("n_a", "A note", parent = "p"),
            task("t_z", "zebra", parent = "p", rank = "A"),
            task("t_b", "bee", parent = "p", rank = "B"),
            task("t_c", "cat", parent = "p"),
        )
        assertEquals(listOf("t_z", "t_b", "n_a", "t_c"), order(records, "p"))
        assertEquals(listOf("p", "t_z", "t_b", "n_a", "t_c"),
            ProjectTree.build(records).map { it.id })
    }

    @Test
    fun `a rank that is not one is ignored`() {
        val records = listOf(
            project("p", "P"),
            task("t_a", "a", parent = "p", rank = "not a rank"),
            task("t_b", "b", parent = "p", rank = "V"),
        )
        assertEquals(listOf("t_b", "t_a"), order(records, "p"))
    }

    @Test
    fun `dragging to the top moves only that item`() {
        val after = apply(house, ProjectTree.reorder("t_roof", "p_house", 0, house))
        assertEquals(listOf("t_roof", "n_quote", "t_call", "t_paint"), order(after, "p_house"))
    }

    @Test
    fun `dragging into the middle moves only that item`() {
        // Before the third row (t_paint).
        val after = apply(house, ProjectTree.reorder("n_quote", "p_house", 2, house))
        assertEquals(listOf("t_call", "n_quote", "t_paint", "t_roof"), order(after, "p_house"))
    }

    @Test
    fun `dragging to the bottom moves only that item`() {
        val after = apply(house, ProjectTree.reorder("n_quote", "p_house", 4, house))
        assertEquals(listOf("t_call", "t_paint", "t_roof", "n_quote"), order(after, "p_house"))
    }

    @Test
    fun `an index past the end means the bottom`() {
        val after = apply(house, ProjectTree.reorder("t_call", "p_house", 99, house))
        assertEquals(listOf("n_quote", "t_paint", "t_roof", "t_call"), order(after, "p_house"))
    }

    @Test
    fun `the first arrangement ranks the project as it is shown`() {
        val writes = ProjectTree.reorder("t_roof", "p_house", 1, house)
        assertEquals(setOf("n_quote", "t_call", "t_paint", "t_roof"), writes.map { it.id }.toSet())
        assertTrue(writes.all { Rank.valid(it.fields["rank"]) })
        // Nothing else about them changes.
        writes.forEach { w ->
            val before = house.first { it.id == w.id }
            assertEquals(before.fields, w.fields - "rank")
        }
    }

    @Test
    fun `once ranked a drag writes the dragged item alone`() {
        val ranked = apply(house, ProjectTree.reorder("t_roof", "p_house", 0, house))
        val writes = ProjectTree.reorder("t_call", "p_house", 0, ranked)
        assertEquals(listOf("t_call"), writes.map { it.id })
        assertEquals(listOf("t_call", "t_roof", "n_quote", "t_paint"),
            order(apply(ranked, writes), "p_house"))
    }

    @Test
    fun `the other items always keep their order`() {
        // Every drag of every item to every place in House.
        val ids = order(house, "p_house")
        for (id in ids) for (at in 0..ids.size) {
            val after = order(apply(house, ProjectTree.reorder(id, "p_house", at, house)), "p_house")
            assertEquals("$id to $at", ids - id, after - id)
            val expected = (ids - id).toMutableList()
                .apply { add(if (at > ids.indexOf(id)) at - 1 else at, id) }
            assertEquals("$id to $at", expected, after)
        }
    }

    @Test
    fun `dropping an item where it already is writes nothing`() {
        // Above itself, and just below itself.
        assertEquals(emptyList<EntityRecord>(), ProjectTree.reorder("t_call", "p_house", 1, house))
        assertEquals(emptyList<EntityRecord>(), ProjectTree.reorder("t_call", "p_house", 2, house))
    }

    @Test
    fun `dropping into another project files it there, at that place`() {
        val writes = ProjectTree.reorder("t_call", "p_work", 0, house)
        val after = apply(house, writes)
        assertEquals("p_work", after.first { it.id == "t_call" }.fields["parent"])
        assertEquals(listOf("t_call", "t_mail"), order(after, "p_work"))
        assertEquals(listOf("n_quote", "t_paint", "t_roof"), order(after, "p_house"))
    }

    @Test
    fun `a legacy task dropped into another project takes that project's slug`() {
        val records = listOf(
            project("p_house", "House"), project("p_work", "Work"),
            task("t_old", "old", project = "house"),
        )
        val moved = ProjectTree.reorder("t_old", "p_work", 0, records).single()
        assertEquals("p_work", moved.fields["parent"])
        assertEquals("work", moved.fields["project"])
    }

    @Test
    fun `dropping among the loose items takes it out of its project`() {
        val after = apply(house, ProjectTree.reorder("t_paint", null, 1, house))
        val paint = after.first { it.id == "t_paint" }
        assertNull(paint.fields["parent"])
        assertEquals(listOf("n_loose", "t_paint", "t_loose"), order(after, null))
    }

    @Test
    fun `dropping on a closed project's heading puts it first there`() {
        // The heading's place is index 0, whether the project is open or not.
        val after = apply(house, ProjectTree.reorder("t_loose", "p_house", 0, house))
        assertEquals("t_loose", order(after, "p_house").first())
    }

    @Test
    fun `dropping into an empty project files it there`() {
        val records = house + project("p_empty", "Empty")
        val after = apply(records, ProjectTree.reorder("t_roof", "p_empty", 0, records))
        assertEquals(listOf("t_roof"), order(after, "p_empty"))
    }

    @Test
    fun `equal ranks from two devices are sorted out on the next drag`() {
        val records = listOf(
            project("p", "P"),
            task("t_a", "a", parent = "p", rank = "V"),
            task("t_b", "b", parent = "p", rank = "V"),
            task("t_c", "c", parent = "p", rank = "W"),
        )
        val after = apply(records, ProjectTree.reorder("t_c", "p", 0, records))
        assertEquals(listOf("t_c", "t_a", "t_b"), order(after, "p"))
        val ranks = order(after, "p").map { id -> after.first { it.id == id }.fields["rank"]!! }
        assertEquals(ranks.size, ranks.toSet().size)
    }

    @Test
    fun `a project is not dragged`() {
        assertEquals(emptyList<EntityRecord>(), ProjectTree.reorder("p_house", "p_work", 0, house))
    }

    @Test
    fun `an item is not dropped into another item`() {
        assertEquals(emptyList<EntityRecord>(), ProjectTree.reorder("t_call", "t_roof", 0, house))
    }

    @Test
    fun `an item that does not exist writes nothing`() {
        assertEquals(emptyList<EntityRecord>(), ProjectTree.reorder("t_gone", "p_house", 0, house))
    }

    @Test
    fun `sub-tasks are not dragged and keep their own order`() {
        val records = house + listOf(
            task("t_sub_b", "b step", parent = "t_call"),
            note("n_sub", "step note", parent = "t_call"),
        )
        assertEquals(emptyList<EntityRecord>(), ProjectTree.reorder("t_sub_b", "p_house", 0, records))
        val after = apply(records, ProjectTree.reorder("t_call", "p_house", 0, records))
        assertEquals(listOf("n_sub", "t_sub_b"), ProjectTree.children("t_call", after).map { it.id })
    }

    @Test
    fun `moving to another project from the menu drops the old place`() {
        val ranked = apply(house, ProjectTree.reorder("t_roof", "p_house", 0, house))
        val roof = ranked.first { it.id == "t_roof" }
        assertNull(ProjectTree.moved(roof.fields, "p_work", ranked)["rank"])
        // Filed into the project it is already in, it keeps its place.
        assertEquals(roof.fields["rank"], ProjectTree.moved(roof.fields, "p_house", ranked)["rank"])
    }
}

package com.hubidubitask.mobile.tree

import com.hubidubitask.core.EntityRecord

/**
 * The Projects view: a flat list of projects, each holding its items — notes
 * and tasks alike. A task may hold sub-tasks, which are not listed here but
 * open with it ([children]). Projects do not nest inside each other; they are the
 * containers, and the items are what moves between them.
 *
 * The shape and the move rules are pure functions rather than logic inside a
 * composable, because reparenting has real invariants worth testing.
 *
 * Nesting comes from an explicit `parent` field. A legacy task carries only the
 * project *slug* it was filed under, so [build] falls back to matching that
 * against a project's slug — otherwise every pre-existing task would appear at
 * the top level the first time the tree is shown.
 */
object ProjectTree {

    data class Node(
        val record: EntityRecord,
        val depth: Int,
        val hasChildren: Boolean,
    ) {
        val id: String get() = record.id
        val isProject: Boolean get() = record.type == "project"
        val isNote: Boolean get() = record.type == "note"
        val title: String get() = com.hubidubitask.mobile.browse.ItemDetail.cleanName(
            record.fields["title"] ?: record.fields["text"] ?: record.id)
        val done: Boolean get() = record.fields["done"] == "true"
        /** An item belonging to no project: the loose ones listed at the end. */
        val isFree: Boolean get() = !isProject && depth == 0
    }

    /**
     * Everything the Projects view holds: the containers and every kind of
     * item that can go in one.
     *
     * Captures land as inbox items until they are clarified, so leaving those
     * out means a note you just wrote is simply not in the view you filed it
     * into — it looks lost, and there is nowhere in the app to find it.
     */
    fun records(
        projects: List<EntityRecord>,
        nextActions: List<EntityRecord>,
        notes: List<EntityRecord>,
        inbox: List<EntityRecord>,
    ): List<EntityRecord> = projects + nextActions + notes + inbox

    fun slugOf(title: String): String =
        title.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')

    /** The project this record belongs to, or null when it sits at the top. */
    fun parentOf(record: EntityRecord, projectIdBySlug: Map<String, String>): String? {
        // A project is always top level: it is a container, never contained.
        if (record.type == "project") return null
        record.fields["parent"]?.takeIf { it.isNotBlank() }?.let { return it }
        // Legacy: filed under a project slug before nesting existed.
        val slug = record.fields["project"]?.takeIf { it.isNotBlank() && it != "inbox" }
        return slug?.let { projectIdBySlug[it] }
    }

    /**
     * Projects first (alphabetically), each followed by its items; then any
     * items that belong to no project.
     *
     * An item whose project was deleted is shown at the top level rather than
     * silently dropped — one the user cannot see is worse than one out of place.
     */
    fun build(
        records: List<EntityRecord>,
        collapsed: Set<String> = emptySet(),
    ): List<Node> {
        val projects = records.filter { it.type == "project" }
        val itemsOf = groups(records)

        val out = mutableListOf<Node>()
        projects.sortedBy { (it.fields["title"] ?: it.id).lowercase() }.forEach { proj ->
            val items = itemsOf[proj.id].orEmpty()
            out += Node(proj, 0, items.isNotEmpty())
            if (proj.id !in collapsed) {
                items.forEach { out += Node(it, 1, false) }
            }
        }
        itemsOf[null].orEmpty().forEach { out += Node(it, 0, false) }
        return out
    }

    /**
     * The items of each project (keyed by its id; null for the ones in no
     * project), in the order they are shown.
     *
     * Items placed by hand carry a `rank` and come first, in that order. The
     * rest follow notes first, then alphabetically: reference material reads
     * as context for the actions underneath it. A project nobody has arranged
     * has no ranks at all, so it reads that way throughout.
     */
    fun groups(records: List<EntityRecord>): Map<String?, List<EntityRecord>> {
        val projects = records.filter { it.type == "project" }
        val projectIds = projects.map { it.id }.toSet()
        val projectIdBySlug = projects.associate { slugOf(it.fields["title"] ?: it.id) to it.id }

        val itemsOf = LinkedHashMap<String?, MutableList<EntityRecord>>()
        // Sub-tasks are not rows of their own: they open with their parent,
        // so the list stays one line per thing to do.
        records.filter { it.type != "project" && !isSubItem(it, records) }.forEach { rec ->
            val parent = parentOf(rec, projectIdBySlug)?.takeIf { it in projectIds }
            itemsOf.getOrPut(parent) { mutableListOf() }.add(rec)
        }
        return itemsOf.mapValues { (_, items) -> items.sortedWith(itemOrder) }
    }

    private fun rankOf(rec: EntityRecord): String? = rec.fields["rank"]?.takeIf { Rank.valid(it) }

    private val itemOrder: Comparator<EntityRecord> =
        compareBy<EntityRecord> { if (rankOf(it) != null) 0 else 1 }
            .thenBy { rankOf(it).orEmpty() }
            .thenByDescending { it.type == "note" }
            .thenBy { (it.fields["title"] ?: it.fields["text"] ?: it.id).lowercase() }
            .thenBy { it.id }

    /**
     * The records to write so that [id] is shown at [index] among the items
     * of [targetParent] (a project's id, or null for the ones in no project).
     * [index] counts the rows as they are shown now, the dragged one included,
     * so "before the third row" is 2 wherever the item comes from.
     *
     * Only the dragged item moves: every other item keeps its place. Usually
     * that is one record, the item with a new rank (and a new project when
     * it was dropped into another). The first time a project is arranged,
     * its items have no ranks yet, so they are all given ones that keep the
     * order they are already shown in. The same happens when two ranks are
     * equal, which edits made on two devices at once can cause.
     *
     * Empty when nothing changes, and for a project or a sub-task, which are
     * not dragged.
     */
    fun reorder(id: String, targetParent: String?, index: Int,
                records: List<EntityRecord>): List<EntityRecord> {
        val self = records.firstOrNull { it.id == id } ?: return emptyList()
        if (self.type == "project" || isSubItem(self, records)) return emptyList()
        val projects = records.filter { it.type == "project" }
        if (targetParent != null && projects.none { it.id == targetParent }) return emptyList()

        val groups = groups(records)
        val shown = groups[targetParent].orEmpty()
        val from = shown.indexOfFirst { it.id == id }
        val at = index.coerceIn(0, shown.size)
        // Dropped just above or just below itself: where it already is.
        if (from >= 0 && (at == from || at == from + 1)) return emptyList()

        val others = shown.filter { it.id != id }
        val slot = if (from >= 0 && at > from) at - 1 else at
        val sameGroup = from >= 0
        val fields = if (sameGroup) self.fields else moved(self.fields, targetParent, projects)

        val ranks = others.map { rankOf(it) }
        val ordered = ranks.all { it != null } &&
            ranks.zipWithNext().all { (a, b) -> a!! < b!! }
        if (ordered) {
            val rank = Rank.between(ranks.getOrNull(slot - 1), ranks.getOrNull(slot))
            return listOf(self.copy(fields = fields + ("rank" to rank)))
        }
        // Rank the whole project once, in the order it is shown.
        val arranged = others.toMutableList().apply { add(slot, self.copy(fields = fields)) }
        val keys = Rank.sequence(arranged.size)
        return arranged.mapIndexedNotNull { i, rec ->
            if (rec.id != id && rec.fields["rank"] == keys[i]) null
            else rec.copy(fields = rec.fields + ("rank" to keys[i]))
        }
    }

    /**
     * An item whose parent is another item (a Todoist sub-task, say) rather
     * than a project. One whose parent no longer exists is not one: it is
     * shown at the top level rather than lost.
     */
    fun isSubItem(rec: EntityRecord, records: List<EntityRecord>): Boolean {
        if (rec.type == "project") return false
        val parent = rec.fields["parent"]?.takeIf { it.isNotBlank() } ?: return false
        val holder = records.firstOrNull { it.id == parent } ?: return false
        return holder.type != "project"
    }

    /** The items directly under [id]: a task's sub-tasks, notes first, then by name. */
    fun children(id: String, records: List<EntityRecord>): List<EntityRecord> =
        records.filter { it.type != "project" && it.fields["parent"] == id }
            .sortedWith(compareByDescending<EntityRecord> { it.type == "note" }
                .thenBy { (it.fields["title"] ?: it.fields["text"] ?: it.id).lowercase() })

    /**
     * Whether [id] may be filed under [newParent] (null = no project).
     * Projects are containers and never move; only items do.
     */
    fun canMove(id: String, newParent: String?, records: List<EntityRecord>): Boolean {
        val self = records.firstOrNull { it.id == id } ?: return false
        if (self.type == "project") return false
        if (newParent == null) return true
        val target = records.firstOrNull { it.id == newParent } ?: return false
        return target.type == "project"
    }

    /**
     * An item's fields once filed under [parentId] (null = no project). A task
     * also names its project by slug, and [parentOf] reads that slug when there
     * is no parent, so the slug moves too: otherwise "No project" would leave
     * the task in the project it was in.
     *
     * Its place in the old project means nothing in the new one, so the rank
     * goes: it lands after the items arranged there by hand.
     */
    fun moved(fields: Map<String, String?>, parentId: String?,
              projects: List<EntityRecord>): Map<String, String?> {
        val out = fields.toMutableMap()
        if (parentId.isNullOrBlank() || parentId != fields["parent"]) out.remove("rank")
        if (parentId.isNullOrBlank()) out.remove("parent") else out["parent"] = parentId
        if (!fields["project"].isNullOrBlank()) {
            if (parentId.isNullOrBlank()) out["project"] = "inbox"
            else projects.firstOrNull { it.id == parentId && it.type == "project" }
                ?.let { out["project"] = slugOf(it.fields["title"] ?: it.id) }
        }
        return out
    }

    /** Valid destinations for [id], as (id, label); null means no project. */
    fun moveTargets(id: String, records: List<EntityRecord>): List<Pair<String?, String>> {
        val self = records.firstOrNull { it.id == id }
        if (self == null || self.type == "project") return emptyList()
        return listOf<Pair<String?, String>>(null to "No project") +
            records.filter { it.type == "project" }
                .sortedBy { (it.fields["title"] ?: it.id).lowercase() }
                .map { it.id to (it.fields["title"] ?: it.id) }
    }
}

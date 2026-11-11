package com.hubidubitask.mobile.tree

/**
 * Where an item dragged in the Projects view would land, worked out from the
 * rows on screen. Pure, so it is tested without a screen.
 */
object DropTarget {

    /**
     * A row on screen, top to bottom in the same units as the pointer.
     * [itemIndex] is the item's place in its group, or null for the row that
     * heads the group (a project's name, or the label over the loose items).
     * [group] is the project's id, or null for the items in no project.
     */
    data class Slot(val group: String?, val itemIndex: Int?, val top: Float, val bottom: Float)

    /** Drop as row [index] of [group]; [lineY] is where to draw the line that shows it. */
    data class Target(val group: String?, val index: Int, val lineY: Float)

    /**
     * Above the middle of an item's row means before it, below means after.
     * On a group's heading the item goes first in that group. Between rows,
     * or above or below them all, the nearest row decides.
     */
    fun at(slots: List<Slot>, y: Float): Target? {
        if (slots.isEmpty()) return null
        val slot = slots.firstOrNull { y >= it.top && y < it.bottom }
            ?: slots.minBy { if (y < it.top) it.top - y else y - it.bottom }
        val index = slot.itemIndex ?: return Target(slot.group, 0, slot.bottom)
        return if (y < (slot.top + slot.bottom) / 2) Target(slot.group, index, slot.top)
        else Target(slot.group, index + 1, slot.bottom)
    }
}

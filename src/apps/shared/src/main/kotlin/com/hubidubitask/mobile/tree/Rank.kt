package com.hubidubitask.mobile.tree

/**
 * Sort keys for items arranged by hand: strings that sort in plain string
 * order, with room for a new key between any two.
 *
 * A key is a fraction written in base 62 after an implied "0.", using the
 * digits 0-9, A-Z and a-z, which are in ASCII order. It never ends in "0", so
 * every fraction has exactly one spelling. Putting an item between two others
 * writes a key for that item alone: its neighbours keep theirs.
 */
object Rank {

    private const val DIGITS = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz"
    private const val BASE = 62

    /** Whether [key] is one this object could have written. */
    fun valid(key: String?): Boolean =
        !key.isNullOrEmpty() && key.last() != '0' && key.all { DIGITS.indexOf(it) >= 0 }

    /**
     * A key after [before] and before [after]; null means no bound on that side.
     * [before] must sort before [after] when both are given.
     */
    fun between(before: String?, after: String?): String {
        require(before == null || valid(before)) { "not a rank: $before" }
        require(after == null || valid(after)) { "not a rank: $after" }
        require(before == null || after == null || before < after) { "$before is not before $after" }
        return midpoint(before.orEmpty(), after)
    }

    /** [n] keys in order, spread evenly so later inserts have room on every side. */
    fun sequence(n: Int): List<String> {
        if (n <= 0) return emptyList()
        var width = 1
        var span = BASE.toLong()
        while (span < (n + 1) * 8L) { width++; span *= BASE }
        val step = span / (n + 1)
        return (1..n).map { i -> encode(i * step, width).trimEnd('0') }
    }

    private fun encode(value: Long, width: Int): String {
        val out = CharArray(width)
        var v = value
        for (i in width - 1 downTo 0) { out[i] = DIGITS[(v % BASE).toInt()]; v /= BASE }
        return String(out)
    }

    private fun digit(c: Char) = DIGITS.indexOf(c)

    // a < b; a may be "" (zero); b null means one (no upper bound).
    private fun midpoint(a: String, b: String?): String {
        if (b != null) {
            // Copy the digits the two share, reading a missing digit of a as 0.
            var n = 0
            while (n < b.length && (a.getOrNull(n) ?: '0') == b[n]) n++
            if (n > 0) return b.substring(0, n) + midpoint(a.drop(n), b.substring(n))
        }
        val da = a.firstOrNull()?.let(::digit) ?: 0
        val db = b?.firstOrNull()?.let(::digit) ?: BASE
        if (db - da > 1) return DIGITS[(da + db) / 2].toString()
        // The first digits are next to each other: b's first digit alone fits
        // when b goes on after it, otherwise keep a's and go one digit deeper.
        if (b != null && b.length > 1) return b.substring(0, 1)
        return DIGITS[da] + midpoint(a.drop(1), null)
    }
}

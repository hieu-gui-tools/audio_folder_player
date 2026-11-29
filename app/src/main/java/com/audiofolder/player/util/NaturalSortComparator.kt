package com.audiofolder.player.util

/**
 * Compares filenames/strings in natural human order (e.g. Track2 before Track10,
 * Lesson01 before Lesson2 before Lesson10) without overflowing on arbitrarily long digits.
 */
object NaturalSortComparator : Comparator<String> {

    override fun compare(first: String?, second: String?): Int {
        if (first === second) return 0
        if (first == null) return -1
        if (second == null) return 1

        var i = 0
        var j = 0
        val len1 = first.length
        val len2 = second.length

        while (i < len1 && j < len2) {
            val c1 = first[i]
            val c2 = second[j]

            if (c1.isDigit() && c2.isDigit()) {
                val start1 = i
                while (i < len1 && first[i].isDigit()) i++
                val start2 = j
                while (j < len2 && second[j].isDigit()) j++

                val cmp = compareNumberRuns(
                    first.substring(start1, i),
                    second.substring(start2, j)
                )
                if (cmp != 0) return cmp
            } else {
                val lower1 = c1.lowercaseChar()
                val lower2 = c2.lowercaseChar()
                if (lower1 != lower2) {
                    return lower1.compareTo(lower2)
                }
                i++
                j++
            }
        }

        val lenCmp = (len1 - i).compareTo(len2 - j)
        if (lenCmp != 0) return lenCmp

        return first.compareTo(second, ignoreCase = false)
    }

    private fun compareNumberRuns(run1: String, run2: String): Int {
        val trimmed1 = run1.trimStart('0')
        val trimmed2 = run2.trimStart('0')

        if (trimmed1.length != trimmed2.length) {
            return trimmed1.length.compareTo(trimmed2.length)
        }
        val lexical = trimmed1.compareTo(trimmed2)
        if (lexical != 0) return lexical

        // Deterministic tie-breaker when numeric values are equal (e.g. "01" vs "1")
        return run1.length.compareTo(run2.length)
    }
}

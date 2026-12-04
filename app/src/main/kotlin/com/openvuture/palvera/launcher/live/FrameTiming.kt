package com.openvuture.palvera.launcher.live

/** Frame gaps and draw times of one outline or turn, for the log: how smooth it ran on this phone. */
internal class FrameTiming {
    private val gaps = ArrayList<Long>()
    private val draws = ArrayList<Long>()

    fun add(gapNanos: Long, drawNanos: Long) {
        gaps += gapNanos
        draws += drawNanos
    }

    fun summary(): String {
        if (gaps.isEmpty()) return "no frames"
        val vsync = gaps.sorted()[gaps.size / 2]
        // Where in the outline the long gaps fall tells a slow start from contention throughout.
        var elapsed = 0L
        val longGaps = ArrayList<String>()
        gaps.forEachIndexed { index, gap ->
            elapsed += gap
            if (gap > vsync * 2 && longGaps.size < MAX_LISTED) longGaps += "${ms(elapsed)}:${ms(gap)}/draw ${ms(draws[index])}"
        }
        val missed = gaps.count { it > vsync * 3 / 2 }
        return "${gaps.size} frames, median gap ${ms(vsync)}, longest gap ${ms(gaps.max())}, $missed missed, " +
            "draw mean ${ms(draws.sum() / draws.size)} max ${ms(draws.max())}, long gaps at $longGaps"
    }

    private fun ms(nanos: Long) = "%.1f".format(java.util.Locale.ROOT, nanos / 1_000_000.0)

    private companion object {
        const val MAX_LISTED = 20
    }
}

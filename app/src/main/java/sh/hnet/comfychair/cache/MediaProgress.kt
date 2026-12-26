package sh.hnet.comfychair.cache

import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * How far along each item's fetch is, by [MediaCacheKey.keyString]: the Gallery's tiles show it as a percentage in
 * their placeholders while the bytes are on their way. Null when the fraction isn't known — nothing being fetched,
 * or the server didn't say how long the file is — and the placeholder's ring then spins without a number.
 */
object MediaProgress {
    private val fractions = ConcurrentHashMap<String, MutableStateFlow<Float?>>()

    /** One item's fetch fraction (0..1), null when unknown; what the tile's placeholder watches. */
    fun flow(key: String): StateFlow<Float?> = target(key)

    /** [fraction] (0..1) of the fetch is done: only whole percents move it, so a fast file doesn't redraw the grid. */
    fun update(key: String, fraction: Float) {
        val flow = target(key)
        val current = flow.value
        if (current == null || (current * 100).toInt() != (fraction * 100).toInt()) flow.value = fraction
    }

    /** The fetch is over or gone: the placeholder is back to its indeterminate ring. */
    fun clear(key: String) {
        target(key).value = null
    }

    /** Every item's fetch (a refresh, a disconnect, the caches cleared). */
    fun clearAll() {
        fractions.values.forEach { it.value = null }
    }

    private fun target(key: String): MutableStateFlow<Float?> =
        fractions.getOrPut(key) { MutableStateFlow(null) }
}
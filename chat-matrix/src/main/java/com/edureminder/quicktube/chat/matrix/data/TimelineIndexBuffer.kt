package com.edureminder.quicktube.chat.matrix.data

/**
 * Maintains a 1:1 slot list aligned with the Matrix Rust SDK's `TimelineDiff` indices.
 *
 * Non-message timeline items (date dividers, read markers, state events) are stored as `null`
 * placeholders instead of being filtered eagerly. This guarantees that subsequent `Insert`, `Set`,
 * `Remove`, `PopFront`, `PopBack`, and `Truncate` diffs target the exact SDK index.
 */
class TimelineIndexBuffer<T> {
    private val slots = mutableListOf<T?>()

    val rawSize: Int get() = slots.size

    fun reset(values: List<T?>) {
        slots.clear()
        slots.addAll(values)
    }

    fun append(values: List<T?>) {
        slots.addAll(values)
    }

    fun pushBack(value: T?) {
        slots.add(value)
    }

    fun pushFront(value: T?) {
        slots.add(0, value)
    }

    fun popFront() {
        if (slots.isNotEmpty()) slots.removeAt(0)
    }

    fun popBack() {
        if (slots.isNotEmpty()) slots.removeAt(slots.lastIndex)
    }

    fun insert(index: Int, value: T?) {
        slots.add(index.coerceIn(0, slots.size), value)
    }

    fun set(index: Int, value: T?) {
        if (index in slots.indices) {
            slots[index] = value
        }
    }

    fun remove(index: Int) {
        if (index in slots.indices) {
            slots.removeAt(index)
        }
    }

    fun truncate(length: Int) {
        val target = length.coerceIn(0, slots.size)
        while (slots.size > target) {
            slots.removeAt(slots.lastIndex)
        }
    }

    fun clear() {
        slots.clear()
    }

    fun visibleItems(): List<T> = slots.filterNotNull()
}

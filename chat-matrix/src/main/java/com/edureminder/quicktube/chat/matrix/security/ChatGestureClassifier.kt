package com.edureminder.quicktube.chat.matrix.security

/**
 * Classifies the private-chat entry gesture.
 *
 * The caller must schedule [resolve] after [interTapTimeoutMs] of inactivity.
 * A four-tap result is only a request to begin authenticated reset; it must
 * never delete data directly from the gesture callback.
 */
enum class ChatGesture {
    INITIAL_SETUP,
    DAILY_UNLOCK,
    PANIC_RESET_AUTH_REQUIRED,
}

class ChatGestureClassifier(
    private val interTapTimeoutMs: Long = DEFAULT_INTER_TAP_TIMEOUT_MS,
    private val minTapSpacingMs: Long = DEFAULT_MIN_TAP_SPACING_MS,
) {
    private var tapCount: Int = 0
    private var lastTapAtMs: Long? = null

    init {
        require(interTapTimeoutMs in 400L..500L) {
            "The gesture window must remain within the configured 400–500ms range."
        }
        require(minTapSpacingMs >= 0L && minTapSpacingMs < interTapTimeoutMs)
    }

    /**
     * Records an event timestamped with a monotonic clock (for example,
     * SystemClock.elapsedRealtime()). Returns false for too-fast duplicate taps.
     */
    fun recordTap(elapsedRealtimeMs: Long): Boolean {
        require(elapsedRealtimeMs >= 0L)
        val previous = lastTapAtMs
        if (previous != null) {
            val delta = elapsedRealtimeMs - previous
            if (delta < 0L) {
                reset()
                return false
            }
            if (delta < minTapSpacingMs) return false
            if (delta > interTapTimeoutMs) reset()
        }

        tapCount += 1
        lastTapAtMs = elapsedRealtimeMs
        return true
    }

    /**
     * Resolve only after the inactivity window has elapsed. Call from a
     * cancellable UI coroutine; never use wall-clock time for gesture timing.
     */
    fun resolve(elapsedRealtimeMs: Long): ChatGesture? {
        require(elapsedRealtimeMs >= 0L)
        val last = lastTapAtMs ?: return null
        if (elapsedRealtimeMs - last < interTapTimeoutMs) return null

        val completedCount = tapCount
        reset()
        return when (completedCount) {
            2 -> ChatGesture.DAILY_UNLOCK
            4 -> ChatGesture.PANIC_RESET_AUTH_REQUIRED
            10 -> ChatGesture.INITIAL_SETUP
            else -> null
        }
    }

    fun reset() {
        tapCount = 0
        lastTapAtMs = null
    }

    companion object {
        const val DEFAULT_INTER_TAP_TIMEOUT_MS = 450L
        const val DEFAULT_MIN_TAP_SPACING_MS = 65L
    }
}

package com.edureminder.quicktube.chat.matrix.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatGestureClassifierTest {
    @Test
    fun doubleTapResolvesAsDailyUnlockOnlyAfterWindow() {
        val classifier = ChatGestureClassifier()
        assertTrue(classifier.recordTap(100L))
        assertTrue(classifier.recordTap(250L))
        assertNull(classifier.resolve(699L))
        assertEquals(ChatGesture.DAILY_UNLOCK, classifier.resolve(700L))
    }

    @Test
    fun fourTapsResolveAsAuthenticatedResetRequest() {
        val classifier = ChatGestureClassifier()
        listOf(100L, 180L, 260L, 340L).forEach { assertTrue(classifier.recordTap(it)) }
        assertEquals(ChatGesture.PANIC_RESET_AUTH_REQUIRED, classifier.resolve(790L))
    }

    @Test
    fun tenTapsResolveAsInitialSetup() {
        val classifier = ChatGestureClassifier()
        (0 until 10).forEach { assertTrue(classifier.recordTap(it * 80L + 100L)) }
        assertEquals(ChatGesture.INITIAL_SETUP, classifier.resolve(1270L))
    }

    @Test
    fun unknownTapCountDoesNothing() {
        val classifier = ChatGestureClassifier()
        classifier.recordTap(100L)
        classifier.recordTap(180L)
        classifier.recordTap(260L)
        assertNull(classifier.resolve(710L))
    }

    @Test
    fun tooFastDuplicateTapIsIgnored() {
        val classifier = ChatGestureClassifier()
        assertTrue(classifier.recordTap(100L))
        assertFalse(classifier.recordTap(120L))
        assertEquals(ChatGesture.DAILY_UNLOCK, classifier.resolve(550L))
    }

    @Test
    fun staleSequenceStartsANewGesture() {
        val classifier = ChatGestureClassifier()
        classifier.recordTap(100L)
        classifier.recordTap(200L)
        assertTrue(classifier.recordTap(800L))
        assertNull(classifier.resolve(1250L))
    }
}

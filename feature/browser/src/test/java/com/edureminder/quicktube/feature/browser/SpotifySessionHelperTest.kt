package com.edureminder.quicktube.feature.browser

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpotifySessionHelperTest {
    @Test
    fun detectsNonEmptySpDcCookieOnly() {
        assertTrue(hasSpotifyAuthCookie("sp_t=anon123; sp_dc=token_value; sp_landing=home"))
        assertTrue(hasSpotifyAuthCookie("sp_dc=abc"))
        assertFalse(hasSpotifyAuthCookie("sp_t=anon123; sp_landing=home"))
        assertFalse(hasSpotifyAuthCookie("sp_dc=; sp_t=anon123"))
        assertFalse(hasSpotifyAuthCookie("sp_dc=   "))
        assertFalse(hasSpotifyAuthCookie("other_sp_dc=abc"))
        assertFalse(hasSpotifyAuthCookie(""))
        assertFalse(hasSpotifyAuthCookie(null))
    }
}

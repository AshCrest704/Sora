package com.ashcrest.sora

import com.ashcrest.sora.scripts.UserScript
import com.ashcrest.sora.scripts.UserScriptMatcher
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UserScriptMatcherTest {

    private fun script(
        match: List<String>,
        exclude: List<String> = emptyList(),
        enabled: Boolean = true,
    ) = UserScript(
        name = "demo",
        sourceCode = "",
        enabled = enabled,
        matchRules = match,
        excludeRules = exclude,
    )

    @Test
    fun pathWildcardMatches() {
        assertTrue(UserScriptMatcher.matches(script(listOf("https://example.com/*")), "https://example.com/a/b"))
    }

    @Test
    fun starCrossesSlashesLikeChromeMatchPatterns() {
        assertFalse(UserScriptMatcher.matches(script(listOf("https://example.com/*")), "https://example.com"))
        assertTrue(UserScriptMatcher.matches(script(listOf("https://example.com/*.js")), "https://example.com/a.js"))
        assertTrue(UserScriptMatcher.matches(script(listOf("https://example.com/*.js")), "https://example.com/a/b.js"))
    }

    @Test
    fun doubleStarCrossesSlashes() {
        assertTrue(UserScriptMatcher.matches(script(listOf("https://example.com/**")), "https://example.com/a/b/c"))
    }

    @Test
    fun excludeWinsOverMatch() {
        val target = script(
            match = listOf("https://example.com/*"),
            exclude = listOf("https://example.com/private/*"),
        )
        assertTrue(UserScriptMatcher.matches(target, "https://example.com/public"))
        assertFalse(UserScriptMatcher.matches(target, "https://example.com/private/x"))
    }

    @Test
    fun disabledScriptNeverMatches() {
        assertFalse(UserScriptMatcher.matches(script(listOf("https://example.com/*"), enabled = false), "https://example.com/a"))
    }

    @Test
    fun allUrlsMatchesOnlyHttpSchemes() {
        val target = script(listOf("<all_urls>"))
        assertTrue(UserScriptMatcher.matches(target, "https://example.com/a"))
        assertTrue(UserScriptMatcher.matches(target, "http://example.com/a"))
        assertFalse(UserScriptMatcher.matches(target, "file:///sdcard/a.html"))
    }

    @Test
    fun blankPatternNeverMatches() {
        assertFalse(UserScriptMatcher.globMatches("", "https://example.com"))
    }
}
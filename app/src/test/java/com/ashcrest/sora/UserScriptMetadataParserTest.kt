package com.ashcrest.sora

import com.ashcrest.sora.scripts.UserScriptMetadataParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UserScriptMetadataParserTest {

    private val sample = """
        // ==UserScript==
        // @name         Demo Script
        // @namespace    demo
        // @version      1.2.3
        // @description  just a demo
        // @match        https://example.com/*
        // @include      https://other.com/*
        // @exclude      https://example.com/private/*
        // @run-at       document-start
        // @grant        GM_getValue
        // @grant        GM_setValue
        // @require      https://cdn.example.com/lib.js
        // @connect      api.example.com
        // @updateURL    https://example.com/demo.meta.js
        // ==/UserScript==
        console.log('hi');
    """.trimIndent()

    @Test
    fun parsesCommonMetadata() {
        val meta = UserScriptMetadataParser.parse(sample) ?: error("metadata should parse")
        assertEquals("Demo Script", meta.name)
        assertEquals("1.2.3", meta.version)
        assertEquals("document-start", meta.runAt)
        assertEquals(listOf("https://example.com/*"), meta.matchRules)
        assertEquals(listOf("https://other.com/*"), meta.includeRules)
        assertEquals(listOf("https://example.com/private/*"), meta.excludeRules)
        assertEquals(listOf("GM_getValue", "GM_setValue"), meta.grants)
        assertEquals(listOf("https://cdn.example.com/lib.js"), meta.requires)
        assertEquals(listOf("api.example.com"), meta.connectHosts)
        assertEquals("https://example.com/demo.meta.js", meta.updateUrl)
    }

    @Test
    fun missingHeaderReturnsNull() {
        assertNull(UserScriptMetadataParser.parse("console.log(1)"))
    }

    @Test
    fun missingNameReturnsNull() {
        val source = "// ==UserScript==\n// @version 1\n// ==/UserScript=="
        assertNull(UserScriptMetadataParser.parse(source))
    }

    @Test
    fun includeRulesAreMergedIntoMatchRules() {
        val script = UserScriptMetadataParser.toUserScript(sample) ?: error("script should parse")
        assertTrue(script.matchRules.contains("https://example.com/*"))
        assertTrue(script.matchRules.contains("https://other.com/*"))
        assertEquals(1, script.requireUrls.size)
    }

    @Test
    fun downloadUrlIsUsedAsFallbackUpdateUrl() {
        val source = """
            // ==UserScript==
            // @name  Demo
            // @downloadURL https://example.com/demo.user.js
            // ==/UserScript==
        """.trimIndent()
        val meta = UserScriptMetadataParser.parse(source)
        assertEquals("https://example.com/demo.user.js", meta?.updateUrl)
    }
}
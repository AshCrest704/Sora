package com.ashcrest.sora

import com.ashcrest.sora.util.UrlResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlResolverTest {

    @Test
    fun blankInputReturnsNull() {
        assertNull(UrlResolver.resolve("   "))
    }

    @Test
    fun explicitSchemeIsKept() {
        val result = UrlResolver.resolve("https://example.com/a?b=1")
        assertTrue(result is UrlResolver.Result.Url)
        assertEquals("https://example.com/a?b=1", (result as UrlResolver.Result.Url).url)
    }

    @Test
    fun schemeIsLowercased() {
        val result = UrlResolver.resolve("HTTPS://Example.com/Path")
        assertEquals("https://Example.com/Path", (result as UrlResolver.Result.Url).url)
    }

    @Test
    fun bareHostBecomesHttpsUrl() {
        val result = UrlResolver.resolve("www.bing.com/search?q=sora")
        assertTrue(result is UrlResolver.Result.Url)
        assertEquals("https://www.bing.com/search?q=sora", (result as UrlResolver.Result.Url).url)
    }

    @Test
    fun localhostWithPortIsUrl() {
        val result = UrlResolver.resolve("localhost:8080/health")
        assertEquals("https://localhost:8080/health", (result as UrlResolver.Result.Url).url)
    }

    @Test
    fun ipv4IsUrl() {
        val result = UrlResolver.resolve("192.168.1.1:9090")
        assertTrue(result is UrlResolver.Result.Url)
    }

    @Test
    fun plainWordsBecomeSearch() {
        val result = UrlResolver.resolve("sora 浏览器")
        assertTrue(result is UrlResolver.Result.Search)
        val search = result as UrlResolver.Result.Search
        assertEquals("sora 浏览器", search.query)
        assertTrue(search.url.startsWith("https://www.bing.com/search?q="))
    }

    @Test
    fun searchEngineIsRespected() {
        val result = UrlResolver.resolve("kotlin", UrlResolver.SearchEngine.BAIDU)
        assertTrue((result as UrlResolver.Result.Search).url.startsWith("https://www.baidu.com/s?wd="))
    }

    @Test
    fun searchQueryIsEncoded() {
        val result = UrlResolver.resolve("a b")
        assertTrue((result as UrlResolver.Result.Search).url.contains("a%20b"))
    }

    @Test
    fun unknownEngineFallsBackToBing() {
        assertEquals(UrlResolver.SearchEngine.BING, UrlResolver.SearchEngine.fromId("nope"))
    }
}
package com.openvuture.palvera.launcher

import android.app.SearchManager
import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.openvuture.palvera.data.WebSearchEngine
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WebSearchTest {

    @Test
    fun defaultUsesTheSystemSearchWhereThereIsOne() {
        val intent = WebSearch.intentFor("two words", WebSearchEngine.Default, hasSystemSearch = true)

        assertEquals(Intent.ACTION_WEB_SEARCH, intent.action)
        assertEquals("two words", intent.getStringExtra(SearchManager.QUERY))
    }

    @Test
    fun defaultOpensTheBrowserWithoutASystemSearch() {
        val intent = WebSearch.intentFor("two words", WebSearchEngine.Default, hasSystemSearch = false)

        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("https://duckduckgo.com/?q=two%20words", intent.dataString)
    }

    @Test
    fun aChosenEngineWinsOverTheSystemSearch() {
        val intent = WebSearch.intentFor("two words", WebSearchEngine.Ecosia, hasSystemSearch = true)

        assertEquals("https://www.ecosia.org/search?q=two%20words", intent.dataString)
    }
}

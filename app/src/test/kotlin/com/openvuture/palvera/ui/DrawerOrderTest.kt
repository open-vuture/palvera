package com.openvuture.palvera.ui

import com.openvuture.palvera.data.DrawerOrder
import com.openvuture.palvera.launcher.InstalledApp
import com.openvuture.palvera.launcher.SearchResult
import org.junit.Assert.assertEquals
import org.junit.Test

class DrawerOrderTest {

    private fun app(label: String, installedAt: Long) =
        SearchResult.App(InstalledApp(label.lowercase(), "Main", 0L, label, installedAt), rank = 0)

    private val camera = app("Camera", installedAt = 300)
    private val atlas = app("Atlas", installedAt = 100)
    private val maps = app("Maps", installedAt = 300)
    private val apps = listOf(maps, camera, atlas)

    private fun labels(order: DrawerOrder, custom: List<String> = emptyList()) =
        inDrawerOrder(apps, order, custom) { it.app.label }.map { it.app.label }

    @Test
    fun `by name is alphabetical`() {
        assertEquals(listOf("Atlas", "Camera", "Maps"), labels(DrawerOrder.Name))
    }

    @Test
    fun `newest first, and apps installed together by name`() {
        assertEquals(listOf("Camera", "Maps", "Atlas"), labels(DrawerOrder.InstallDate))
    }

    @Test
    fun `custom keeps the arrangement and puts apps not yet arranged after it by name`() {
        assertEquals(listOf("Maps", "Atlas", "Camera"), labels(DrawerOrder.Custom, listOf(maps.app.componentKey)))
    }

    @Test
    fun `an arrangement holding an uninstalled app skips it`() {
        assertEquals(listOf("Camera", "Atlas", "Maps"), labels(DrawerOrder.Custom, listOf("gone/Main@0", camera.app.componentKey)))
    }

    @Test
    fun `arranging keeps a hidden app's place and appends apps new to the arrangement`() {
        assertEquals(listOf("c", "hidden", "a", "b"), arranged(listOf("a", "hidden", "b", "c"), listOf("c", "a", "b")))
        assertEquals(listOf("new", "a", "b"), arranged(listOf("a", "b"), listOf("new", "a", "b")))
        assertEquals(listOf("b", "a"), arranged(emptyList(), listOf("b", "a")))
    }
}


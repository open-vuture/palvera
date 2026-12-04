package com.openvuture.palvera.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppCustomizationTest {

    private val key = "com.example/com.example.Main@0"

    private fun roundTrip(customization: AppCustomization): AppCustomization? =
        AppCustomization.decode(customization.encode())

    @Test
    fun `a customisation survives encoding`() {
        val original = AppCustomization(
            componentKey = key,
            customLabel = "Mail",
            borrowedIconFrom = "other/Act@0",
            tags = setOf("work", "daily"),
            hidden = true,
        )
        assertEquals(original, roundTrip(original))
    }

    @Test
    fun `a label containing the field separator survives`() {
        // The separator is '|', and a user renaming an app to "Work | Mail" is not exotic.
        val original = AppCustomization(componentKey = key, customLabel = "Work | Mail")
        assertEquals("Work | Mail", roundTrip(original)?.customLabel)
    }

    @Test
    fun `a label containing the tag separator survives`() {
        val original = AppCustomization(componentKey = key, customLabel = "Bank, Cards")
        assertEquals("Bank, Cards", roundTrip(original)?.customLabel)
    }

    @Test
    fun `a label containing a backslash survives`() {
        // The escape character itself, the case that breaks naive escaping.
        val original = AppCustomization(componentKey = key, customLabel = """back\slash""")
        assertEquals("""back\slash""", roundTrip(original)?.customLabel)
    }

    @Test
    fun `tags containing separators survive`() {
        val original = AppCustomization(componentKey = key, tags = setOf("a,b", "c|d"))
        assertEquals(setOf("a,b", "c|d"), roundTrip(original)?.tags)
    }

    @Test
    fun `a corrupt entry decodes to null rather than throwing`() {
        assertNull(AppCustomization.decode("nonsense"))
        assertNull(AppCustomization.decode(""))
        assertNull(AppCustomization.decode("||||"))
    }

    @Test
    fun `an untouched customisation is default`() {
        assertTrue(AppCustomization(key).isDefault)
        assertFalse(AppCustomization(key, hidden = true).isDefault)
        assertFalse(AppCustomization(key, customLabel = "x").isDefault)
        assertFalse(AppCustomization(key, tags = setOf("x")).isDefault)
    }
}

class AppCustomizationsTest {

    private val mail = "com.mail/Main@0"
    private val maps = "com.maps/Main@0"

    @Test
    fun `renaming an app changes the label the UI shows`() {
        val app = InstalledApp("com.mail", "Main", 0L, "Email")
        val customizations = AppCustomizations().with(app.componentKey) { it.copy(customLabel = "Mail") }

        assertEquals("Mail", customizations.labelFor(app))
    }

    @Test
    fun `an app with no customisation keeps its own label`() {
        val app = InstalledApp("com.mail", "Main", 0L, "Email")
        assertEquals("Email", AppCustomizations().labelFor(app))
    }

    @Test
    fun `undoing every change drops the entry instead of keeping an empty one`() {
        // Otherwise the store grows forever with entries that say nothing.
        val customizations = AppCustomizations()
            .with(mail) { it.copy(hidden = true) }
            .with(mail) { it.copy(hidden = false) }

        assertTrue(customizations.encode().isEmpty())
        assertNull(customizations[mail])
    }

    @Test
    fun `hidden keys are collected`() {
        val customizations = AppCustomizations()
            .with(mail) { it.copy(hidden = true) }
            .with(maps) { it.copy(customLabel = "Karten") }

        assertEquals(setOf(mail), customizations.hiddenKeys)
        assertTrue(customizations.isHidden(mail))
        assertFalse(customizations.isHidden(maps))
    }

    @Test
    fun `tags are listed once and sorted`() {
        val customizations = AppCustomizations()
            .with(mail) { it.copy(tags = setOf("work", "daily")) }
            .with(maps) { it.copy(tags = setOf("daily", "travel")) }

        assertEquals(listOf("daily", "travel", "work"), customizations.allTags)
        assertEquals(setOf(mail, maps), customizations.keysTagged("daily"))
    }

    @Test
    fun `the whole set survives encoding`() {
        val customizations = AppCustomizations()
            .with(mail) { it.copy(customLabel = "Mail", tags = setOf("work")) }
            .with(maps) { it.copy(hidden = true) }

        val restored = AppCustomizations.decode(customizations.encode())
        assertEquals(customizations[mail], restored[mail])
        assertEquals(customizations[maps], restored[maps])
    }
}

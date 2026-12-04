package com.openvuture.palvera.launcher

import org.junit.Assert.assertEquals
import org.junit.Test

private fun fakeApp(label: String) = InstalledApp(
    packageName = "test." + label.lowercase().replace(Regex("[^a-z0-9]"), ""),
    activityName = "MainActivity",
    profileSerial = 0L,
    label = label,
)

class AppSearchTest {

    /** Feeds apps in the alphabetical order the repository produces, then ranks them. */
    private fun ranked(query: String, vararg labels: String): List<String> {
        val apps = labels.map(::fakeApp).sortedBy { it.searchLabel }
        return AppSearch.rank(apps, query).map { it.app.label }
    }

    @Test
    fun `blank query returns everything unchanged`() {
        val apps = listOf("Maps", "Gmail").map(::fakeApp)
        assertEquals(apps, AppSearch.rank(apps, "   ").map { it.app })
    }

    @Test
    fun `a renamed app is found under the name the user gave it`() {
        // The label comes from customisations, so a rename must change what finds the app.
        val apps = listOf(fakeApp("Email"))
        val found = AppSearch.rank(apps, "mail", labelOf = { "Mail" })

        assertEquals(1, found.size)
        assertEquals(AppSearch.RANK_LABEL_PREFIX, found.single().rank)
    }

    @Test
    fun `ranks order apps before weak contact matches`() {
        // The tiers are one shared scale, so a contact source can interleave with these.
        assertEquals(true, AppSearch.RANK_LABEL_PREFIX < AppSearch.RANK_WORD_PREFIX)
        assertEquals(true, AppSearch.RANK_WORD_PREFIX < AppSearch.RANK_INITIALS)
        assertEquals(true, AppSearch.RANK_INITIALS < AppSearch.RANK_SUBSTRING)
    }

    @Test
    fun `a label starting with the query beats one merely containing it`() {
        // Plain substring matching would put Gmail first for "ma".
        assertEquals(listOf("Maps", "Gmail"), ranked("ma", "Gmail", "Maps"))
    }

    @Test
    fun `a later word is matched by its own prefix`() {
        assertEquals(listOf("Google Play"), ranked("pla", "Google Play", "Signal"))
    }

    @Test
    fun `word prefix outranks a plain substring`() {
        // "Google Play" matches at a word start, "Displayer" only inside a word.
        assertEquals(listOf("Google Play", "Displayer"), ranked("play", "Displayer", "Google Play"))
    }

    @Test
    fun `initials match`() {
        assertEquals(listOf("Google Play"), ranked("gp", "Google Play"))
    }

    @Test
    fun `label prefix outranks initials`() {
        // "Gp Tracker" starts with the query; "Google Play" only matches by initials.
        assertEquals(listOf("Gp Tracker", "Google Play"), ranked("gp", "Google Play", "Gp Tracker"))
    }

    @Test
    fun `matching is case insensitive in both directions`() {
        assertEquals(listOf("Maps"), ranked("MAPS", "Maps"))
        assertEquals(listOf("MAPS"), ranked("maps", "MAPS"))
    }

    @Test
    fun `non-matching apps are dropped`() {
        assertEquals(emptyList<String>(), ranked("zzz", "Maps", "Gmail"))
    }

    @Test
    fun `separators other than space split words`() {
        assertEquals(listOf("K-9 Mail"), ranked("9", "K-9 Mail"))
        assertEquals(listOf("F.Droid"), ranked("dro", "F.Droid"))
    }

    @Test
    fun `equal tiers keep the incoming alphabetical order`() {
        assertEquals(
            listOf("Calculator", "Calendar", "Camera"),
            ranked("ca", "Camera", "Calendar", "Calculator"),
        )
    }

    @Test
    fun `component key separates two activities of one package`() {
        val first = fakeApp("Settings").copy(activityName = "A")
        val second = fakeApp("Settings").copy(activityName = "B")
        assertEquals(2, setOf(first.componentKey, second.componentKey).size)
    }

    @Test
    fun `component key separates the same app in two profiles`() {
        val personal = fakeApp("Mail").copy(profileSerial = 0L)
        val work = fakeApp("Mail").copy(profileSerial = 10L)
        assertEquals(2, setOf(personal.componentKey, work.componentKey).size)
    }

    @Test
    fun `a typo still finds the app, ranked last`() {
        val apps = listOf(fakeApp("Home Assistant"), fakeApp("Phone"))
        val results = AppSearch.rank(apps, "hoime")

        assertEquals(listOf("Home Assistant"), results.map { it.app.label })
        assertEquals(AppSearch.RANK_TYPO, results.single().rank)
    }

    @Test
    fun `swapped letters and a missing one count as typos`() {
        assertEquals(AppSearch.RANK_TYPO, AppSearch.rankOf("calendar", "clanedar"))
        assertEquals(AppSearch.RANK_TYPO, AppSearch.rankOf("whatsapp", "whtsapp"))
        assertEquals(AppSearch.RANK_TYPO, AppSearch.rankOf("google maps", "mpas"))
    }

    @Test
    fun `short queries get no typo tolerance`() {
        assertEquals(null, AppSearch.rankOf("maps", "mx"))
        assertEquals(null, AppSearch.rankOf("clock", "xyz"))
    }

    @Test
    fun `an exact match outranks a typo match`() {
        val results = AppSearch.rank(listOf(fakeApp("Hime"), fakeApp("Home")), "home")
        assertEquals("Home", results.first().app.label)
    }
}


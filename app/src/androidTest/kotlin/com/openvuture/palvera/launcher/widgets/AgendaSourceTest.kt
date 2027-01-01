package com.openvuture.palvera.launcher.widgets

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.net.Uri
import android.provider.CalendarContract
import android.provider.CalendarContract.Attendees
import android.provider.CalendarContract.Calendars
import android.provider.CalendarContract.Events
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import java.util.TimeZone
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Runs against the device's own calendar provider, in local calendars that are removed again. */
@SdkSuppress(minSdkVersion = 29)
@RunWith(AndroidJUnit4::class)
class AgendaSourceTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val resolver = instrumentation.targetContext.contentResolver
    private val now = System.currentTimeMillis()

    @Before
    fun setUp() {
        // The app itself never asks for WRITE_CALENDAR, so the test borrows the shell's.
        instrumentation.uiAutomation.adoptShellPermissionIdentity(
            Manifest.permission.READ_CALENDAR,
            Manifest.permission.WRITE_CALENDAR,
        )
        removeCalendars()
    }

    @After
    fun tearDown() {
        removeCalendars()
        instrumentation.uiAutomation.dropShellPermissionIdentity()
    }

    @Test
    fun leavesOutHiddenCalendarsAndDeclinedEvents() {
        val shown = addCalendar("shown", isVisible = true)
        val hidden = addCalendar("hidden", isVisible = false)
        addEvent(hidden, "$PREFIX hidden", hoursAhead = 1)
        addEvent(shown, "$PREFIX declined", hoursAhead = 2, answer = Attendees.ATTENDEE_STATUS_DECLINED)
        addEvent(shown, "$PREFIX accepted", hoursAhead = 3, answer = Attendees.ATTENDEE_STATUS_ACCEPTED)
        addEvent(shown, "$PREFIX own", hoursAhead = 4)

        val titles = AgendaSource(instrumentation.targetContext).upcoming(now, limit = 50)
            .map { it.title }
            .filter { it.startsWith(PREFIX) }

        assertEquals(listOf("$PREFIX accepted", "$PREFIX own"), titles)
    }

    private fun addCalendar(name: String, isVisible: Boolean): Long = insert(
        asSyncAdapter(Calendars.CONTENT_URI),
        ContentValues().apply {
            put(Calendars.ACCOUNT_NAME, ACCOUNT)
            put(Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL)
            put(Calendars.OWNER_ACCOUNT, ACCOUNT)
            put(Calendars.NAME, name)
            put(Calendars.CALENDAR_DISPLAY_NAME, name)
            put(Calendars.CALENDAR_ACCESS_LEVEL, Calendars.CAL_ACCESS_OWNER)
            put(Calendars.VISIBLE, if (isVisible) 1 else 0)
            put(Calendars.SYNC_EVENTS, 1)
        },
    )

    private fun addEvent(calendar: Long, title: String, hoursAhead: Int, answer: Int? = null) {
        val begin = now + hoursAhead * HOUR_MS
        val event = insert(
            Events.CONTENT_URI,
            ContentValues().apply {
                put(Events.CALENDAR_ID, calendar)
                put(Events.TITLE, title)
                put(Events.DTSTART, begin)
                put(Events.DTEND, begin + HOUR_MS)
                put(Events.EVENT_TIMEZONE, TimeZone.getDefault().id)
            },
        )
        if (answer == null) return
        insert(
            Attendees.CONTENT_URI,
            ContentValues().apply {
                put(Attendees.EVENT_ID, event)
                put(Attendees.ATTENDEE_EMAIL, ACCOUNT)
                put(Attendees.ATTENDEE_STATUS, answer)
            },
        )
    }

    private fun insert(uri: Uri, values: ContentValues): Long = ContentUris.parseId(checkNotNull(resolver.insert(uri, values)))

    private fun removeCalendars() {
        resolver.delete(asSyncAdapter(Calendars.CONTENT_URI), "${Calendars.ACCOUNT_NAME} = ?", arrayOf(ACCOUNT))
    }

    /** Only a sync adapter may create or delete a calendar. */
    private fun asSyncAdapter(uri: Uri): Uri = uri.buildUpon()
        .appendQueryParameter(CalendarContract.CALLER_IS_SYNCADAPTER, "true")
        .appendQueryParameter(Calendars.ACCOUNT_NAME, ACCOUNT)
        .appendQueryParameter(Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL)
        .build()

    private companion object {
        const val ACCOUNT = "agenda-source-test"
        const val PREFIX = "agenda-source-test:"
        const val HOUR_MS = 60 * 60 * 1000L
    }
}

package com.openvuture.palvera.launcher.widgets

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import android.util.Log
import com.openvuture.palvera.R
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/** All-day events carry [day]: stored as UTC midnight, they fall on the wrong local day otherwise. */
data class AgendaEvent(val title: String, val begin: Long, val day: LocalDate?)

/** Needs READ_CALENDAR ([hasAccess]); blocking, run off the main thread. */
class AgendaSource(private val context: Context) {

    fun hasAccess(): Boolean =
        context.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    /** Up to [limit] events that have not ended yet, within [daysAhead] days of [now], soonest first. */
    fun upcoming(now: Long, daysAhead: Int = DAYS_AHEAD, limit: Int = LIMIT): List<AgendaEvent> {
        if (!hasAccess()) return emptyList()
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
            // A day back, so an all-day event of today (a UTC midnight east of Greenwich) is found.
            ContentUris.appendId(it, now - DAY_MS)
            ContentUris.appendId(it, now + daysAhead * DAY_MS)
        }.build()
        val columns = arrayOf(
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
        )
        return try {
            context.contentResolver.query(uri, columns, SHOWN_AND_NOT_DECLINED, null, "${CalendarContract.Instances.BEGIN} ASC")?.use { cursor ->
                val today = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate()
                val untitled = context.getString(R.string.widget_agenda_untitled)
                buildList {
                    while (cursor.moveToNext() && size < limit) {
                        val title = cursor.getString(0).orEmpty().ifBlank { untitled }
                        val begin = cursor.getLong(1)
                        val end = cursor.getLong(2)
                        if (cursor.getInt(3) == 1) {
                            // The end is the UTC midnight after the last day, so it is exclusive.
                            if (utcDate(end) <= today) continue
                            add(AgendaEvent(title, begin, maxOf(utcDate(begin), today)))
                        } else {
                            if (end <= now) continue
                            add(AgendaEvent(title, begin, day = null))
                        }
                    }
                }
            }.orEmpty()
        } catch (e: SecurityException) {
            Log.w(TAG, "calendar access was revoked", e)
            emptyList()
        }
    }

    private fun utcDate(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

    private companion object {
        const val TAG = "AgendaSource"
        const val DAY_MS = 24 * 60 * 60 * 1000L
        const val DAYS_AHEAD = 7
        const val LIMIT = 3

        /** An event without attendees may carry no answer at all, and SQL drops NULL from a bare `!=`. */
        const val SHOWN_AND_NOT_DECLINED =
            "${CalendarContract.Instances.VISIBLE} = 1 AND " +
                "(${CalendarContract.Instances.SELF_ATTENDEE_STATUS} IS NULL OR " +
                "${CalendarContract.Instances.SELF_ATTENDEE_STATUS} != ${CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED})"
    }
}

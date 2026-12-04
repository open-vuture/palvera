package com.openvuture.palvera.launcher

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.util.Log
import androidx.core.content.ContextCompat

/** Queries on demand: no copy of the address book is held in memory. */
class ContactSource(private val context: Context) {

    fun hasPermission(): Boolean = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.READ_CONTACTS,
    ) == PackageManager.PERMISSION_GRANTED

    /** Returns empty without the permission so search keeps working with one source fewer. */
    fun search(query: String, limit: Int = DEFAULT_LIMIT): List<SearchResult.Contact> {
        if (query.isBlank() || !hasPermission()) return emptyList()

        val uri = Uri.withAppendedPath(
            ContactsContract.Contacts.CONTENT_FILTER_URI,
            Uri.encode(query),
        )

        return try {
            context.contentResolver.query(
                uri,
                arrayOf(
                    ContactsContract.Contacts._ID,
                    ContactsContract.Contacts.LOOKUP_KEY,
                    ContactsContract.Contacts.DISPLAY_NAME_PRIMARY,
                    ContactsContract.Contacts.PHOTO_THUMBNAIL_URI,
                ),
                null,
                null,
                "${ContactsContract.Contacts.DISPLAY_NAME_PRIMARY} ASC",
            )?.use { cursor ->
                val results = mutableListOf<SearchResult.Contact>()
                val idColumn = cursor.getColumnIndexOrThrow(ContactsContract.Contacts._ID)
                val lookupColumn = cursor.getColumnIndexOrThrow(ContactsContract.Contacts.LOOKUP_KEY)
                val nameColumn =
                    cursor.getColumnIndexOrThrow(ContactsContract.Contacts.DISPLAY_NAME_PRIMARY)
                val photoColumn =
                    cursor.getColumnIndexOrThrow(ContactsContract.Contacts.PHOTO_THUMBNAIL_URI)

                while (cursor.moveToNext() && results.size < limit) {
                    val name = cursor.getString(nameColumn) ?: continue
                    results += SearchResult.Contact(
                        id = cursor.getLong(idColumn),
                        name = name,
                        lookupKey = cursor.getString(lookupColumn).orEmpty(),
                        photoUri = cursor.getString(photoColumn),
                        // Prefix before substring, the same rule as the app ranker, so the merged list is coherent.
                        rank = if (name.startsWith(query, ignoreCase = true)) {
                            RANK_NAME_PREFIX
                        } else {
                            RANK_NAME_CONTAINS
                        },
                    )
                }
                results
            } ?: emptyList()
        } catch (e: SecurityException) {
            // Permission revoked between the check and the query.
            Log.w(TAG, "contact permission went away mid-query", e)
            emptyList()
        } catch (e: Exception) {
            Log.w(TAG, "contact lookup failed for a query of ${query.length} characters", e)
            emptyList()
        }
    }

    fun open(contact: SearchResult.Contact): Intent = Intent(Intent.ACTION_VIEW).apply {
        data = ContactsContract.Contacts.getLookupUri(contact.id, contact.lookupKey)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    private companion object {
        const val TAG = "ContactSource"
        const val DEFAULT_LIMIT = 8

        // Between the app tiers: beats a weak app match, loses to an app name starting with the query.
        const val RANK_NAME_PREFIX = 15
        const val RANK_NAME_CONTAINS = 35
    }
}

package com.airfiber.phone

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.CallLog
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class Contact(
    val id: Long,
    val name: String,
    val number: String,
    val photoUri: String?
)

object ContactsRepository {

    fun hasContactsPermission(context: Context) =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    fun hasCallLogPermission(context: Context) =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG) ==
            PackageManager.PERMISSION_GRANTED

    /** Reads the phone's contacts once. Call from a background thread. */
    fun loadContacts(context: Context): List<Contact> {
        if (!hasContactsPermission(context)) return emptyList()
        val out = mutableListOf<Contact>()
        val seen = HashSet<String>()
        val resolver = context.contentResolver
        val cursor = resolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(
                ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER,
                ContactsContract.CommonDataKinds.Phone.PHOTO_URI
            ),
            null, null,
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
        ) ?: return emptyList()

        cursor.use { c ->
            val idIdx = c.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
            val nameIdx = c.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numIdx = c.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
            val photoIdx = c.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.PHOTO_URI)
            while (c.moveToNext()) {
                val number = c.getString(numIdx)?.trim() ?: continue
                if (number.isEmpty() || !seen.add(number)) continue
                out.add(
                    Contact(
                        id = c.getLong(idIdx),
                        name = c.getString(nameIdx) ?: number,
                        number = number,
                        photoUri = c.getString(photoIdx)
                    )
                )
            }
        }
        return out
    }

    /** Reads the system call log once. SIP/AirFiber calls are not in this log; see CallHistory for those. */
    fun loadCallLog(context: Context): List<CallEntry> {
        if (!hasCallLogPermission(context)) return emptyList()
        val out = mutableListOf<CallEntry>()
        val resolver = context.contentResolver
        val cursor = resolver.query(
            CallLog.Calls.CONTENT_URI,
            arrayOf(CallLog.Calls.NUMBER, CallLog.Calls.CACHED_NAME, CallLog.Calls.TYPE, CallLog.Calls.DATE, CallLog.Calls.DURATION),
            null, null,
            "${CallLog.Calls.DATE} DESC LIMIT 200"
        ) ?: return emptyList()

        cursor.use { c ->
            val numIdx = c.getColumnIndexOrThrow(CallLog.Calls.NUMBER)
            val nameIdx = c.getColumnIndexOrThrow(CallLog.Calls.CACHED_NAME)
            val typeIdx = c.getColumnIndexOrThrow(CallLog.Calls.TYPE)
            val dateIdx = c.getColumnIndexOrThrow(CallLog.Calls.DATE)
            val durIdx = c.getColumnIndexOrThrow(CallLog.Calls.DURATION)
            while (c.moveToNext()) {
                val type = c.getInt(typeIdx)
                val direction = when (type) {
                    CallLog.Calls.INCOMING_TYPE -> CallDirection.INCOMING
                    CallLog.Calls.OUTGOING_TYPE -> CallDirection.OUTGOING
                    CallLog.Calls.MISSED_TYPE -> CallDirection.MISSED
                    else -> CallDirection.INCOMING
                }
                out.add(
                    CallEntry(
                        number = c.getString(numIdx) ?: "",
                        name = c.getString(nameIdx),
                        direction = direction,
                        timestamp = c.getLong(dateIdx),
                        durationSec = c.getInt(durIdx)
                    )
                )
            }
        }
        return out
    }

    /** Emits whenever contacts or the call log change on the device, so the UI can refresh. */
    fun observeChanges(context: Context): Flow<Unit> = callbackFlow {
        val handler = Handler(Looper.getMainLooper())
        val observer = object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        val resolver = context.contentResolver
        resolver.registerContentObserver(ContactsContract.Contacts.CONTENT_URI, true, observer)
        resolver.registerContentObserver(CallLog.Calls.CONTENT_URI, true, observer)
        awaitClose { resolver.unregisterContentObserver(observer) }
    }

    fun nameFor(number: String, contacts: List<Contact>): String? =
        contacts.firstOrNull { normalize(it.number) == normalize(number) }?.name

    private fun normalize(number: String) = number.filter { it.isDigit() }.takeLast(10)
}

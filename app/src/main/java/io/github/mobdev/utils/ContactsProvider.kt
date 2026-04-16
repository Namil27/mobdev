package io.github.mobdev.utils

import android.annotation.SuppressLint
import android.content.Context
import android.database.Cursor
import android.provider.ContactsContract
import android.util.Log
import io.github.mobdev.data.Contact

@SuppressLint("Range")
fun Context.fetchAllContacts(): List<Contact> {
    Log.d("FETCH", "fetchAllContacts called")

    contentResolver.query(
        ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
        null,
        null,
        null,
        null
    ).use { cursor: Cursor? ->
        if (cursor == null) return emptyList()

        return buildList {
            while (cursor.moveToNext()) {
                val name = cursor.getString(
                    cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                )

                val phoneNumber = cursor.getString(
                    cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                )

                val email = cursor.getString(
                    cursor.getColumnIndex(ContactsContract.CommonDataKinds.Email.ADDRESS)
                )

                add(Contact(name, phoneNumber, email))
            }
        }
    }
}
package com.horizon.smartswap.engine

import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.provider.ContactsContract
import android.provider.Telephony
import java.io.File
import java.io.FileWriter

class ContactsBackupEngine(private val context: Context) {

    /** Exports all contacts to a VCF file. Returns the file or null on failure. */
    fun exportToFile(): File? {
        return try {
            val vcf = File(context.cacheDir, "contacts_backup.vcf")
            FileWriter(vcf).use { writer ->
                val cursor: Cursor? = context.contentResolver.query(
                    ContactsContract.Contacts.CONTENT_URI, null, null, null, null)
                cursor?.use { c ->
                    while (c.moveToNext()) {
                        val id = c.getString(c.getColumnIndexOrThrow(ContactsContract.Contacts._ID))
                        val name = c.getString(c.getColumnIndexOrThrow(ContactsContract.Contacts.DISPLAY_NAME)) ?: ""
                        writer.write("BEGIN:VCARD\nVERSION:3.0\nFN:$name\n")

                        // Phone numbers
                        val phones = context.contentResolver.query(
                            ContactsContract.CommonDataKinds.Phone.CONTENT_URI, null,
                            "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID}=?", arrayOf(id), null)
                        phones?.use { p ->
                            while (p.moveToNext()) {
                                val num = p.getString(p.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER))
                                writer.write("TEL:$num\n")
                            }
                        }

                        // Emails
                        val emails = context.contentResolver.query(
                            ContactsContract.CommonDataKinds.Email.CONTENT_URI, null,
                            "${ContactsContract.CommonDataKinds.Email.CONTACT_ID}=?", arrayOf(id), null)
                        emails?.use { e ->
                            while (e.moveToNext()) {
                                val addr = e.getString(e.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Email.ADDRESS))
                                writer.write("EMAIL:$addr\n")
                            }
                        }

                        writer.write("END:VCARD\n\n")
                    }
                }
            }
            vcf
        } catch (e: Exception) { e.printStackTrace(); null }
    }

    /** Exports SMS messages to a plain text file. */
    fun exportSmsToFile(): File? {
        return try {
            val file = File(context.cacheDir, "sms_backup.txt")
            FileWriter(file).use { writer ->
                val uri = Uri.parse("content://sms/")
                val cursor = context.contentResolver.query(uri, null, null, null, null)
                cursor?.use { c ->
                    while (c.moveToNext()) {
                        val address = c.getString(c.getColumnIndex("address")) ?: ""
                        val body    = c.getString(c.getColumnIndex("body")) ?: ""
                        val date    = c.getLong(c.getColumnIndex("date"))
                        val type    = c.getInt(c.getColumnIndex("type")) // 1=inbox, 2=sent
                        val dir     = if (type == 2) "SENT" else "INBOX"
                        writer.write("[$dir] $address | ${java.util.Date(date)}\n$body\n---\n")
                    }
                }
            }
            file
        } catch (e: Exception) { e.printStackTrace(); null }
    }

    /** Exports call log to a plain text file. */
    fun exportCallLogToFile(): File? {
        return try {
            val file = File(context.cacheDir, "calllog_backup.txt")
            FileWriter(file).use { writer ->
                val cursor = context.contentResolver.query(
                    android.provider.CallLog.Calls.CONTENT_URI, null, null, null, null)
                cursor?.use { c ->
                    while (c.moveToNext()) {
                        val number   = c.getString(c.getColumnIndex(android.provider.CallLog.Calls.NUMBER)) ?: ""
                        val type     = c.getInt(c.getColumnIndex(android.provider.CallLog.Calls.TYPE))
                        val date     = c.getLong(c.getColumnIndex(android.provider.CallLog.Calls.DATE))
                        val duration = c.getLong(c.getColumnIndex(android.provider.CallLog.Calls.DURATION))
                        val typeStr  = when(type) { 1->"INCOMING"; 2->"OUTGOING"; 3->"MISSED"; else->"UNKNOWN" }
                        writer.write("$typeStr | $number | ${java.util.Date(date)} | ${duration}s\n")
                    }
                }
            }
            file
        } catch (e: Exception) { e.printStackTrace(); null }
    }
}
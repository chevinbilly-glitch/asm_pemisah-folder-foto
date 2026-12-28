package com.angleshootmedia.pemisahfoto

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class BookingItem(
    val id: String = UUID.randomUUID().toString(),
    var eventName: String = "",
    var clientName: String = "",
    var phone: String = "",
    var eventTimeMillis: Long = System.currentTimeMillis() + 86_400_000L,
    var category: String = "Running Event",
    var location: String = "",
    var status: String = "BOOKED", // BOOKED, DP, LUNAS, SELESAI, BATAL
    var totalFee: Long = 0L,
    var dpPaid: Long = 0L,
    var alarmMinutes: Int = 60, // -1=Off, 0=Tepat Waktu, 15, 60, 180, 1440
    var notes: String = ""
) {
    fun formattedDateTime(): String {
        val sdf = SimpleDateFormat("dd MMM yyyy • HH:mm", Locale("id", "ID"))
        return sdf.format(Date(eventTimeMillis))
    }

    fun formattedDayKey(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date(eventTimeMillis))
    }

    fun remainingFee(): Long = maxOf(0L, totalFee - dpPaid)
}

object BookingStore {
    private const val PREFS = "as_media_prefs"
    private const val KEY_BOOKINGS = "bookings_json"

    fun load(context: Context): MutableList<BookingItem> {
        val list = mutableListOf<BookingItem>()
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_BOOKINGS, "[]") ?: "[]"
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    BookingItem(
                        id = o.optString("id", UUID.randomUUID().toString()),
                        eventName = o.optString("eventName", ""),
                        clientName = o.optString("clientName", ""),
                        phone = o.optString("phone", ""),
                        eventTimeMillis = o.optLong("eventTimeMillis", System.currentTimeMillis()),
                        category = o.optString("category", "Running Event"),
                        location = o.optString("location", ""),
                        status = o.optString("status", "BOOKED"),
                        totalFee = o.optLong("totalFee", 0L),
                        dpPaid = o.optLong("dpPaid", 0L),
                        alarmMinutes = o.optInt("alarmMinutes", 60),
                        notes = o.optString("notes", "")
                    )
                )
            }
        } catch (_: Exception) {}
        return list
    }

    fun save(context: Context, list: List<BookingItem>) {
        val arr = JSONArray()
        for (b in list) {
            val o = JSONObject().apply {
                put("id", b.id)
                put("eventName", b.eventName)
                put("clientName", b.clientName)
                put("phone", b.phone)
                put("eventTimeMillis", b.eventTimeMillis)
                put("category", b.category)
                put("location", b.location)
                put("status", b.status)
                put("totalFee", b.totalFee)
                put("dpPaid", b.dpPaid)
                put("alarmMinutes", b.alarmMinutes)
                put("notes", b.notes)
            }
            arr.put(o)
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_BOOKINGS, arr.toString())
            .apply()
    }

    fun toCsv(list: List<BookingItem>): String {
        val sdfDate = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val sdfTime = SimpleDateFormat("HH:mm", Locale.US)
        return buildString {
            appendLine("Tanggal,Jam,Event,Client,WhatsApp,Kategori,Lokasi,Status,Total,DP,Sisa,Catatan")
            for (b in list.sortedBy { it.eventTimeMillis }) {
                val d = Date(b.eventTimeMillis)
                appendLine(
                    "\"${sdfDate.format(d)}\",\"${sdfTime.format(d)}\"," +
                        "\"${b.eventName.replace("\"", "'")}\"," +
                        "\"${b.clientName.replace("\"", "'")}\"," +
                        "\"${b.phone}\",\"${b.category}\"," +
                        "\"${b.location.replace("\"", "'")}\"," +
                        "\"${b.status}\",${b.totalFee},${b.dpPaid},${b.remainingFee()}," +
                        "\"${b.notes.replace("\"", "'")}\""
                )
            }
        }
    }
}

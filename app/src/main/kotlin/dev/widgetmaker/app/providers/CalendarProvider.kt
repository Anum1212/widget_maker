package dev.widgetmaker.app.providers

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.CalendarContract
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

data class EventInfo(val title: String, val start: LocalDateTime, val allDay: Boolean)

/** The next calendar event in the coming week, read from the device calendar. */
class CalendarProvider(private val context: Context) {

    fun hasAccess(): Boolean =
        context.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    fun next(now: LocalDateTime): EventInfo? {
        if (!hasAccess()) return null
        val nowMs = now.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, nowMs - 24 * 3600_000L) // all-day events are stored in UTC
            ContentUris.appendId(it, nowMs + 7 * 24 * 3600_000L)
        }.build()
        val projection = arrayOf(
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
        )
        return runCatching {
            context.contentResolver.query(
                uri, projection,
                "${CalendarContract.Instances.VISIBLE} = 1",
                null, "${CalendarContract.Instances.BEGIN} ASC",
            )?.use { c ->
                while (c.moveToNext()) {
                    val allDay = c.getInt(3) == 1
                    // All-day events use UTC midnights; show them on the local calendar day.
                    val zone = if (allDay) ZoneOffset.UTC else ZoneId.systemDefault()
                    val begin = LocalDateTime.ofInstant(Instant.ofEpochMilli(c.getLong(1)), zone)
                    val end = LocalDateTime.ofInstant(Instant.ofEpochMilli(c.getLong(2)), zone)
                    if (!end.isAfter(now)) continue
                    return@use EventInfo(c.getString(0)?.ifBlank { null } ?: "(No title)", begin, allDay)
                }
                null
            }
        }.getOrNull()
    }

    /** Emits Unit whenever the calendar database changes. */
    fun changes(): Flow<Unit> = callbackFlow {
        if (!hasAccess()) { trySend(Unit); awaitClose { }; return@callbackFlow }
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { trySend(Unit) }
        }
        context.contentResolver.registerContentObserver(CalendarContract.CONTENT_URI, true, observer)
        trySend(Unit)
        awaitClose { context.contentResolver.unregisterContentObserver(observer) }
    }
}

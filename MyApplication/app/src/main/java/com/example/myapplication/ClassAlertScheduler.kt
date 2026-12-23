package com.example.myapplication

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Books the background jobs that send class alerts (see ClassAlertWorker).
 * For each class's next session: a hazard check 30 minutes before, and a
 * reminder 10 minutes before. Called when the app opens, when the timetable
 * changes, and cancelled on sign out.
 *
 * Limit: jobs are booked for the NEXT session of each class. Opening the app
 * books the following week's, so a student who never opens the app again only
 * gets alerts for one week.
 */
object ClassAlertScheduler {
    private const val TAG = "class-alerts"
    const val HAZARD_MINUTES_BEFORE = 30L
    const val REMINDER_MINUTES_BEFORE = 10L

    private const val MINUTE_MS = 60_000L

    private val DAYS = mapOf(
        "Sun" to Calendar.SUNDAY, "Mon" to Calendar.MONDAY, "Tue" to Calendar.TUESDAY,
        "Wed" to Calendar.WEDNESDAY, "Thu" to Calendar.THURSDAY, "Fri" to Calendar.FRIDAY,
        "Sat" to Calendar.SATURDAY
    )

    /** Replaces all booked alerts with ones for the given timetable. */
    fun schedule(context: Context, classes: List<ClassItem>) {
        val wm = WorkManager.getInstance(context)
        wm.cancelAllWorkByTag(TAG)   // drops alerts for deleted or changed classes
        val now = System.currentTimeMillis()
        classes.forEach { c ->
            val start = nextStart(c, now) ?: return@forEach
            enqueue(context, c, start, ClassAlertWorker.KIND_HAZARD,
                start - HAZARD_MINUTES_BEFORE * MINUTE_MS - now, null)
            val untilReminder = start - REMINDER_MINUTES_BEFORE * MINUTE_MS - now
            if (untilReminder >= 0) {
                enqueue(context, c, start, ClassAlertWorker.KIND_REMINDER, untilReminder, null)
            }
        }
        Log.d(TAG, "Booked alerts for ${classes.size} classes")
    }

    /** Cancels every booked alert (used on sign out). */
    fun cancelAll(context: Context) {
        WorkManager.getInstance(context).cancelAllWorkByTag(TAG)
    }

    /**
     * For testing: runs the background job in [delayMinutes] for [c], as if the class
     * started 30 min later, using [hazards] instead of real weather (empty = real weather).
     */
    fun scheduleTest(context: Context, c: ClassItem, delayMinutes: Long, hazards: List<String>) {
        val start = System.currentTimeMillis() + (delayMinutes + HAZARD_MINUTES_BEFORE) * MINUTE_MS
        enqueue(context, c, start, ClassAlertWorker.KIND_HAZARD,
            delayMinutes * MINUTE_MS, hazards.takeIf { it.isNotEmpty() }, test = true)
    }

    /** When this class next starts (milliseconds), at least 10 minutes from now. */
    private fun nextStart(c: ClassItem, now: Long): Long? {
        val day = DAYS[c.day.take(3)] ?: return null
        val minutes = parseClockMinutes(c.startTime) ?: return null
        val cal = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, minutes / 60)
            set(Calendar.MINUTE, minutes % 60)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        while (cal.get(Calendar.DAY_OF_WEEK) != day) cal.add(Calendar.DAY_OF_MONTH, 1)
        // Already started (or starting within the reminder time): next week's session
        if (cal.timeInMillis <= now + REMINDER_MINUTES_BEFORE * MINUTE_MS) cal.add(Calendar.WEEK_OF_YEAR, 1)
        return cal.timeInMillis
    }

    private fun enqueue(
        context: Context, c: ClassItem, startMillis: Long, kind: String,
        delayMillis: Long, testHazards: List<String>?, test: Boolean = false
    ) {
        val start = Calendar.getInstance().apply { timeInMillis = startMillis }
        val hour = start.get(Calendar.HOUR_OF_DAY)
        val minute = start.get(Calendar.MINUTE)
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(start.time)
        val data = workDataOf(
            ClassAlertWorker.KEY_CLASS_ID to c.id,
            ClassAlertWorker.KEY_TITLE to c.courseNameAndCode,
            ClassAlertWorker.KEY_VENUE to c.venue,
            ClassAlertWorker.KEY_START_TIME to "%02d:%02d".format(hour, minute),
            ClassAlertWorker.KEY_START_MINUTE to hour * 60 + minute,
            // Date makes the "no repeats" key unique per session; tests get a fresh key every time
            ClassAlertWorker.KEY_DATE to date + if (test) "-test-${System.currentTimeMillis()}" else "",
            ClassAlertWorker.KEY_KIND to kind,
            ClassAlertWorker.KEY_TEST_HAZARDS to testHazards?.toTypedArray()
        )
        val builder = OneTimeWorkRequestBuilder<ClassAlertWorker>()
            .setInitialDelay(delayMillis.coerceAtLeast(0), TimeUnit.MILLISECONDS)
            .setInputData(data)
            .addTag(TAG)
            .setBackoffCriteria(BackoffPolicy.LINEAR, 5, TimeUnit.MINUTES)
        if (kind == ClassAlertWorker.KIND_HAZARD && testHazards == null) {
            builder.setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
        }
        val name = "class-alert-$kind-${c.id}" + if (test) "-test" else ""
        WorkManager.getInstance(context).enqueueUniqueWork(name, ExistingWorkPolicy.REPLACE, builder.build())
    }
}

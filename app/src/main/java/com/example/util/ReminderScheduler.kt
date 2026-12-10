package com.example.util

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.HomeworkItem
import com.example.data.model.McqTest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private const val REMINDER_CHANNEL_ID = "younex_student_reminders"
private const val EXTRA_TITLE = "extra_reminder_title"
private const val EXTRA_BODY = "extra_reminder_body"
private const val EXTRA_KEY = "extra_reminder_key"
private const val PREFS_NAME = "younex_reminders_prefs"
private const val KEY_ACTIVE_IDS = "active_reminder_keys"

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "You Nex Reminder"
        val body = intent.getStringExtra(EXTRA_BODY) ?: "You have an upcoming study task."
        val key = intent.getStringExtra(EXTRA_KEY).orEmpty()

        // Remove fired reminder key from active set
        if (key.isNotBlank()) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val existing = prefs.getStringSet(KEY_ACTIVE_IDS, emptySet())?.toMutableSet() ?: mutableSetOf()
            if (existing.remove(key)) {
                prefs.edit().putStringSet(KEY_ACTIVE_IDS, existing).apply()
            }
        }

        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                REMINDER_CHANNEL_ID,
                "Exam & Homework Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Local reminders for upcoming CBT exams and homework due dates"
            }
            notificationManager.createNotificationChannel(channel)
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPending = PendingIntent.getActivity(
            context,
            key.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, REMINDER_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPending)
            .build()

        runCatching {
            notificationManager.notify(key.hashCode(), notification)
        }
    }
}

/**
 * Play-Policy compliant local reminder scheduler using AlarmManager.setAndAllowWhileIdle
 * (does NOT require restricted SCHEDULE_EXACT_ALARM permission).
 */
class ReminderScheduler(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    private val _activeKeys = MutableStateFlow(loadActiveKeys())
    val activeKeys: StateFlow<Set<String>> = _activeKeys.asStateFlow()

    fun examKey(testId: String): String = "exam_$testId"
    fun homeworkKey(homeworkId: String): String = "hw_$homeworkId"

    fun toggleExamReminder(test: McqTest, isHindi: Boolean): Result<Pair<Boolean, String>> = runCatching {
        val key = examKey(test.id)
        if (_activeKeys.value.contains(key)) {
            cancelReminder(key)
            val msg = if (isHindi) "एग्ज़ाम रिमाइंडर बंद कर दिया गया।" else "Exam reminder removed."
            return@runCatching false to msg
        }

        val now = System.currentTimeMillis()
        val triggerAt = when {
            test.startAt > now + 15 * 60_000L -> test.startAt - 15 * 60_000L
            test.startAt > now + 60_000L -> now + 60_000L
            else -> now + 2 * 60_000L
        }

        val title = if (isHindi) "CBT टेस्ट शुरू होने वाला है!" else "CBT Exam Starting Soon!"
        val body = if (isHindi) {
            "${test.title} (${test.subject.ifBlank { "Test" }}) 15 मिनट में शुरू होगा। तैयार रहें!"
        } else {
            "${test.title} (${test.subject.ifBlank { "Test" }}) starts in ~15 mins. Get ready!"
        }

        scheduleReminder(key, triggerAt, title, body)
        val msg = if (isHindi) {
            "रिमाइंडर सेट हो गया! टेस्ट से 15 मिनट पहले नोटिफिकेशन मिलेगा।"
        } else {
            "Reminder set! You'll be notified 15 mins before the exam."
        }
        true to msg
    }

    fun toggleHomeworkReminder(hw: HomeworkItem, isHindi: Boolean): Result<Pair<Boolean, String>> = runCatching {
        val key = homeworkKey(hw.id)
        if (_activeKeys.value.contains(key)) {
            cancelReminder(key)
            val msg = if (isHindi) "होमवर्क रिमाइंडर हटा दिया गया।" else "Homework reminder removed."
            return@runCatching false to msg
        }

        val now = System.currentTimeMillis()
        val parsedDue = parseDueDateToMorning(hw.dueDate)
        val triggerAt = if (parsedDue != null && parsedDue > now + 5 * 60_000L) {
            parsedDue
        } else {
            now + 2 * 60 * 60_000L // 2 hours from now if due today or unparseable
        }

        val title = if (isHindi) "होमवर्क जमा करने का रिमाइंडर" else "Homework Due Reminder"
        val body = if (isHindi) {
            "${hw.title} (${hw.subject.ifBlank { "Homework" }}) — अंतिम तिथि: ${hw.dueDate.ifBlank { "आज" }}"
        } else {
            "${hw.title} (${hw.subject.ifBlank { "Homework" }}) — Due: ${hw.dueDate.ifBlank { "Today" }}"
        }

        scheduleReminder(key, triggerAt, title, body)
        val msg = if (isHindi) {
            "होमवर्क रिमाइंडर सेट हो गया!"
        } else {
            "Homework reminder set!"
        }
        true to msg
    }

    private fun scheduleReminder(key: String, triggerAtMillis: Long, title: String, body: String) {
        val intent = Intent(appContext, ReminderReceiver::class.java).apply {
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_BODY, body)
            putExtra(EXTRA_KEY, key)
        }
        val pi = PendingIntent.getBroadcast(
            appContext,
            key.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        } else {
            alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        }

        val updated = _activeKeys.value + key
        saveActiveKeys(updated)
    }

    private fun cancelReminder(key: String) {
        val intent = Intent(appContext, ReminderReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            appContext,
            key.hashCode(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager.cancel(pi)
            pi.cancel()
        }
        val updated = _activeKeys.value - key
        saveActiveKeys(updated)
    }

    private fun parseDueDateToMorning(raw: String): Long? {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return null
        val patterns = listOf("yyyy-MM-dd", "dd-MM-yyyy", "dd/MM/yyyy", "yyyy/MM/dd")
        for (pattern in patterns) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }.parse(trimmed)
            }.getOrNull()
            if (parsed != null) {
                val cal = Calendar.getInstance().apply {
                    time = parsed
                    set(Calendar.HOUR_OF_DAY, 8)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                return cal.timeInMillis
            }
        }
        return null
    }

    private fun loadActiveKeys(): Set<String> {
        return prefs.getStringSet(KEY_ACTIVE_IDS, emptySet())?.toSet() ?: emptySet()
    }

    private fun saveActiveKeys(keys: Set<String>) {
        prefs.edit().putStringSet(KEY_ACTIVE_IDS, keys).apply()
        _activeKeys.value = keys
    }
}

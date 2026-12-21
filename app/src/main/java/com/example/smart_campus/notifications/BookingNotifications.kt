package com.example.smart_campus.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.smart_campus.MainActivity
import com.example.smart_campus.R
import com.example.smart_campus.data.local.SessionState
import com.example.smart_campus.model.dto.Booking
import com.example.smart_campus.model.network.RetrofitClient
import kotlinx.coroutines.delay

private const val CHANNEL = "booking_updates"
private const val OPEN_BOOKING = "com.example.smart_campus.OPEN_BOOKING"

internal data class BookingLink(val owner: String, val id: String)

internal fun Intent.bookingLink(): BookingLink? {
    if (action != OPEN_BOOKING) return null
    val owner = getStringExtra("owner") ?: return null
    val id = getStringExtra("booking") ?: return null
    // MainActivity is exported. Treat incoming IDs as navigation hints only.
    if (owner.toULongOrNull() == null || id.toULongOrNull() == null) return null
    return BookingLink(owner, id)
}

internal class BookingNotifications(private val context: Context, private val owner: String) {
    private val manager = requireNotNull(context.getSystemService(NotificationManager::class.java))
    private val prefs = context.getSharedPreferences("booking_updates", Context.MODE_PRIVATE)
    private val updates = BookingUpdates(RetrofitClient.apiService)
    private var revision = 0L

    fun prepare(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, "Booking updates", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        if (Build.VERSION.SDK_INT >= 33 && !permitted() && !prefs.getBoolean("asked", false)) {
            prefs.edit { putBoolean("asked", true) }
            return true
        }
        return false
    }

    private fun permitted() = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun enabled(): Boolean {
        val account = (RetrofitClient.sessions.state.value as? SessionState.LoggedIn)?.user
        if (account?.id != owner || !account.canBook || RetrofitClient.sessions.remainingMillis() <= 0) return false
        if (!permitted() || !manager.areNotificationsEnabled()) return false
        return Build.VERSION.SDK_INT < 26 ||
            manager.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    suspend fun refresh() {
        if (!enabled()) return
        val previous = if (prefs.contains("time_$owner")) ReviewCursor(
            prefs.getLong("time_$owner", 0), prefs.getStringSet("ids_$owner", emptySet()).orEmpty()
        ) else null
        // Discard an older response arriving after a user action such as cancellation.
        val before = revision
        val next = updates.poll(owner, previous) { revision == before && post(it) }
        if (next != null && next != previous) {
            prefs.edit {
                putLong("time_$owner", next.second)
                putStringSet("ids_$owner", next.ids)
            }
        }
    }

    fun onBookingChanged(booking: Booking) {
        val alert = booking.alertFor(owner) ?: return
        revision++
        post(alert)
    }

    private fun post(alert: BookingAlert): Boolean {
        if (!enabled()) return false
        val tag = "booking.$owner.${alert.bookingId}"
        val intent = Intent(context, MainActivity::class.java).apply {
            action = OPEN_BOOKING
            addCategory(tag)
            putExtra("owner", owner)
            putExtra("booking", alert.bookingId)
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val tap = PendingIntent.getActivity(context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_booking_update)
            .setContentTitle(alert.title)
            .setContentText(alert.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(alert.text))
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setContentIntent(tap)
            .build()
        return try {
            // One entry per booking. Decisions and cancellations replace outdated status.
            manager.notify(tag, 1, notification)
            true
        } catch (_: SecurityException) {
            false // Permission may be revoked while the response is in flight.
        }
    }
}

@Composable
internal fun rememberBookingNotifications(owner: String): BookingNotifications {
    val app = LocalContext.current.applicationContext
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val notifications = remember(owner) { BookingNotifications(app, owner) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(notifications, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (notifications.prepare()) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            while (true) {
                notifications.refresh()
                delay(60_000)
            }
        }
    }
    return notifications
}

internal fun clearBookingNotifications(context: Context) {
    val manager = context.getSystemService(NotificationManager::class.java) ?: return
    for (entry in manager.activeNotifications) {
        if (entry.tag?.startsWith("booking.") == true) manager.cancel(entry.tag, entry.id)
    }
}

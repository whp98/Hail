package com.aistra.hail.services

import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import com.aistra.hail.HailApp.Companion.app
import com.aistra.hail.R
import com.aistra.hail.app.AppManager
import com.aistra.hail.app.HailData
import com.aistra.hail.ui.main.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class PersistentService : Service() {
    private val channelID = javaClass.simpleName
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createNotificationChannel()
        startForeground(101, buildNotification())
        scope.launch {
            while (true) {
                delay(UPDATE_INTERVAL)
                NotificationManagerCompat.from(app).notify(101, buildNotification())
            }
        }
        return START_STICKY
    }

    private fun buildNotification() = NotificationCompat.Builder(this, channelID)
        .setContentTitle(getString(R.string.persistent_notification_title))
        .setContentText(
            if (autoFreezeActive()) getString(R.string.persistent_notification_auto_freeze)
            else getString(R.string.persistent_notification_idle)
        )
        .setSmallIcon(R.drawable.ic_round_frozen)
        .setContentIntent(
            PendingIntent.getActivity(
                app, 0, Intent(app, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
            )
        )
        .setOngoing(true)
        .build()

    /**
     * The auto freeze service will be running if there are unfrozen apps to be frozen
     * after the screen is locked. See HailApp.setAutoFreezeService
     * */
    private fun autoFreezeActive(): Boolean =
        HailData.autoFreezeAfterLock && HailData.checkedList.any {
            it.packageName != app.packageName && it.applicationInfo != null &&
                    !AppManager.isAppFrozen(it.packageName) && !it.whitelisted
        }

    private fun createNotificationChannel() {
        val name = getString(R.string.persistent_notification)
        val importance = NotificationManagerCompat.IMPORTANCE_LOW
        val channel = NotificationChannelCompat.Builder(channelID, importance).setName(name).build()
        NotificationManagerCompat.from(this).createNotificationChannel(channel)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    }

    companion object {
        private const val UPDATE_INTERVAL = 1000L
    }
}
package com.raceengineer.mobile.telemetry

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.raceengineer.mobile.MainActivity

/**
 * Optional Foreground Service that keeps the app alive during a race so Android
 * does not throttle UDP telemetry reception or offline voice alerts when backgrounded.
 */
class TelemetryForegroundService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val port = intent?.getIntExtra(EXTRA_PORT, 20777) ?: 20777
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification(port))
        return START_STICKY
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Race Engineer Telemetria",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Mantém a recepção UDP do F1 25 e o engenheiro de voz ativos durante a corrida."
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(port: Int): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Race Engineer ativo")
            .setContentText("Escutando telemetria F1 25 na porta UDP $port")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "race_engineer_telemetry"
        private const val NOTIFICATION_ID = 20777
        const val ACTION_START = "com.raceengineer.mobile.START_TELEMETRY_FG"
        const val ACTION_STOP = "com.raceengineer.mobile.STOP_TELEMETRY_FG"
        const val EXTRA_PORT = "udp_port"

        fun start(context: Context, port: Int) {
            val intent = Intent(context, TelemetryForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_PORT, port)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, TelemetryForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}

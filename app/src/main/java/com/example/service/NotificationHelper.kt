package com.example.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.FileProvider
import com.example.MainActivity
import java.io.File

object NotificationHelper {
    const val CHANNEL_SHIFT = "shift_events_channel"
    const val CHANNEL_GEOFENCE = "geofence_breach_channel"
    const val CHANNEL_DOWNLOADS = "downloads_channel"

    fun createNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val shiftChannel = NotificationChannel(
                CHANNEL_SHIFT,
                "Shift Submissions & Approvals",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Real-time notifications when employees submit shift reports with photos"
                enableVibration(true)
            }

            val geofenceChannel = NotificationChannel(
                CHANNEL_GEOFENCE,
                "Geofence Security Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Immediate alerts when a clock-in is attempted outside perimeter boundaries"
                enableVibration(true)
            }

            val downloadChannel = NotificationChannel(
                CHANNEL_DOWNLOADS,
                "Document Downloads & Reports",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Notifications when PDFs or CSVs are generated and downloaded to phone storage"
                enableVibration(true)
            }

            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(shiftChannel)
            manager.createNotificationChannel(geofenceChannel)
            manager.createNotificationChannel(downloadChannel)
        }
    }

    fun sendShiftSubmittedNotification(
        context: Context,
        employeeName: String,
        siteName: String,
        photoCount: Int,
        distanceMeters: Float
    ) {
        createNotificationChannels(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_SHIFT)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("New Shift Report Submitted")
            .setContentText("$employeeName completed work at $siteName with $photoCount photos.")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("$employeeName has completed their shift at $siteName with $photoCount verification photos attached.\nGeofence Status: Verified (${"%.1f".format(distanceMeters)}m from center). Awaiting Admin verification.")
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        try {
            NotificationManagerCompat.from(context).notify(System.currentTimeMillis().toInt(), builder.build())
        } catch (_: SecurityException) {
            // Handled gracefully
        }
    }

    fun sendGeofenceBreachNotification(
        context: Context,
        employeeName: String,
        siteName: String,
        distanceMeters: Float,
        allowedRadius: Float
    ) {
        createNotificationChannels(context)

        val intent = Intent(context, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            context,
            1,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val discrepancy = distanceMeters - allowedRadius
        val builder = NotificationCompat.Builder(context, CHANNEL_GEOFENCE)
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setContentTitle("Strict Geofence Block Triggered")
            .setContentText("$employeeName attempted punch ${"%.0f".format(discrepancy)}m outside $siteName.")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("Punch Blocked: $employeeName attempted to submit a shift while ${"%.0f".format(distanceMeters)}m from $siteName (Perimeter: ${"%.0f".format(allowedRadius)}m). Submission was blocked per policy.")
            )
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        try {
            NotificationManagerCompat.from(context).notify(System.currentTimeMillis().toInt(), builder.build())
        } catch (_: SecurityException) {
            // Handled gracefully
        }
    }

    fun sendDownloadCompletedNotification(
        context: Context,
        fileName: String,
        file: File,
        mimeType: String = "application/pdf"
    ) {
        createNotificationChannels(context)

        val uri = try {
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
        } catch (e: Exception) {
            null
        }

        val viewIntent = if (uri != null) {
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(context, MainActivity::class.java)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            file.hashCode(),
            viewIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_DOWNLOADS)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("Download Complete: $fileName")
            .setContentText("Saved to Downloads folder. Tap to view document.")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("$fileName has been successfully generated and saved to your device Downloads/ShiftTrack folder. Tap to open and view.")
            )
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        try {
            NotificationManagerCompat.from(context).notify((System.currentTimeMillis() % 100000).toInt(), builder.build())
        } catch (_: SecurityException) {
            // Handled
        }
    }
}

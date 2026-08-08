package com.example.util

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity

object LocalNotifier {
    private const val CHANNEL_ID = "vaddi_app_notifications"
    private const val CHANNEL_NAME = "Vaddi App Reminders"
    private const val CHANNEL_DESC = "Notifications for loan due dates and overdue collections"
    private const val NOTIFICATION_ID_BASE = 1000

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val importance = NotificationManager.IMPORTANCE_DEFAULT
            val channel = NotificationChannel(CHANNEL_ID, CHANNEL_NAME, importance).apply {
                description = CHANNEL_DESC
            }
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    @SuppressLint("MissingPermission")
    fun sendNotification(context: Context, title: String, message: String, notificationId: Int = NOTIFICATION_ID_BASE) {
        createNotificationChannel(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            context, 
            0, 
            intent, 
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(notificationId, builder.build())
    }

    fun checkAndNotifyOverdueLoans(context: Context, loans: List<com.example.model.Loan>, borrowers: List<com.example.model.Borrower>) {
        val currentTime = System.currentTimeMillis()
        var overdueCount = 0
        var nearestDueName = ""

        for (loan in loans) {
            if (loan.status == "ACTIVE" && loan.dueDate < currentTime) {
                overdueCount++
                val borrower = borrowers.find { it.borrowerId == loan.borrowerId }
                if (nearestDueName.isEmpty() && borrower != null) {
                    nearestDueName = borrower.name
                }
            }
        }

        if (overdueCount > 0) {
            sendNotification(
                context,
                "Overdue Loan Reminder",
                "You have $overdueCount active loan(s) past their due date! ${if (nearestDueName.isNotEmpty()) "Contact $nearestDueName immediately." else ""}",
                1001
            )
        }
    }
}

package com.example.data.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.core.model.ChatMessage
import com.example.core.model.ScheduledRide
import com.example.core.model.Trip
import com.example.core.model.UserRole

/**
 * Service and notification helper for MtaaniRide FCM and local system notifications.
 */
object MtaaniNotificationService {

    const val CHANNEL_RIDES = "mtaani_rides_channel"
    const val CHANNEL_DISPATCH = "mtaani_dispatch_channel"
    const val CHANNEL_SAFETY = "mtaani_safety_channel"

    private const val NOTIF_ID_DRIVER_ARRIVED = 1001
    private const val NOTIF_ID_NEW_RIDE_OFFER = 1002
    private const val NOTIF_ID_SOS_ALERT = 1003

    fun initChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val ridesChannel = NotificationChannel(
                CHANNEL_RIDES,
                "Ride Status Updates",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifications for driver arrival, trip progress, and payment confirmations"
                enableVibration(true)
                enableLights(true)
            }

            val dispatchChannel = NotificationChannel(
                CHANNEL_DISPATCH,
                "Driver Ride Requests & Dispatches",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Urgent alerts when a new ride request is assigned to driver"
                enableVibration(true)
                enableLights(true)
            }

            val safetyChannel = NotificationChannel(
                CHANNEL_SAFETY,
                "Emergency & SOS Safety Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Critical alerts regarding SOS triggers and emergency dispatches"
                enableVibration(true)
                enableLights(true)
            }

            notificationManager.createNotificationChannel(ridesChannel)
            notificationManager.createNotificationChannel(dispatchChannel)
            notificationManager.createNotificationChannel(safetyChannel)
        }
    }

    /**
     * Notify riders that their driver has arrived at the pickup location.
     */
    fun notifyRiderDriverArrived(context: Context, trip: Trip) {
        initChannels(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("EXTRA_NAVIGATE_TO", "ACTIVE_RIDE")
            putExtra("EXTRA_TRIP_ID", trip.id)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIF_ID_DRIVER_ARRIVED,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val vehicleDetails = if (trip.vehicleMakeModel.isNotBlank()) {
            "${trip.vehicleColor} ${trip.vehicleMakeModel} (${trip.vehiclePlate})"
        } else {
            "Your assigned Mtaani driver"
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_RIDES)
            .setSmallIcon(android.R.drawable.ic_dialog_map)
            .setContentTitle("🚖 Driver Arrived at Pickup!")
            .setContentText("${trip.driverName} is waiting at ${trip.pickup.name}. Look for $vehicleDetails.")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("${trip.driverName} has arrived at ${trip.pickup.name}.\n\nVehicle: $vehicleDetails\nDriver Phone: ${trip.driverPhone}")
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_DRIVER_ARRIVED, notification)
        } catch (e: SecurityException) {
            // Permission check caught gracefully
        }
    }

    /**
     * Notify driver that a new ride request has been assigned/offered to them.
     */
    fun notifyDriverNewRideAssigned(context: Context, trip: Trip) {
        initChannels(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("EXTRA_NAVIGATE_TO", "DRIVER_OFFER")
            putExtra("EXTRA_TRIP_ID", trip.id)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIF_ID_NEW_RIDE_OFFER,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_DISPATCH)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("🚨 New Ride Request Assigned • KES ${trip.finalFare.toInt()}")
            .setContentText("Pickup: ${trip.pickup.name} ➔ Drop-off: ${trip.destination.name} (${trip.estimatedDistanceKm} km)")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("New ride request from ${trip.riderName}.\n• Pickup: ${trip.pickup.name}\n• Destination: ${trip.destination.name}\n• Fare: KES ${trip.finalFare.toInt()} (${trip.paymentMethod.name})\n• Est. Distance: ${trip.estimatedDistanceKm} km")
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_NEW_RIDE_OFFER, notification)
        } catch (e: SecurityException) {
            // Permission check caught gracefully
        }
    }

    /**
     * Notify user regarding SOS alert transmission
     */
    fun notifySosAlertTriggered(context: Context, recipientInfo: String, coordinates: String) {
        initChannels(context)

        val notification = NotificationCompat.Builder(context, CHANNEL_SAFETY)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("🚨 Emergency SOS Alert Transmitted")
            .setContentText("Live GPS telemetry sent to 24/7 Safety Command & $recipientInfo.")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("Your emergency alert with GPS coordinates ($coordinates) and active trip details was sent to Mtaani Operations Safety Desk and your emergency contact ($recipientInfo).")
            )
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_SOS_ALERT, notification)
        } catch (e: SecurityException) {
            // Permission check caught gracefully
        }
    }

    /**
     * Notify recipient of a new incoming in-app chat message
     */
    fun notifyNewChatMessage(context: Context, message: ChatMessage) {
        initChannels(context)

        val notifId = (message.timestamp % 10000).toInt() + 4000
        val senderLabel = "${message.senderName} (${if (message.senderRole == UserRole.DRIVER) "Driver" else "Rider"})"

        val notification = NotificationCompat.Builder(context, CHANNEL_RIDES)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("💬 New message from $senderLabel")
            .setContentText(message.text)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("${message.senderName}: \"${message.text}\"")
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notifId, notification)
        } catch (e: SecurityException) {
            // Permission check caught gracefully
        }
    }

    /**
     * Notify driver and rider as scheduled ride departure time approaches
     */
    fun notifyScheduledRideApproaching(context: Context, ride: ScheduledRide, isForDriver: Boolean) {
        initChannels(context)

        val notifId = (ride.scheduledEpochMillis % 10000).toInt() + 5000
        val title = if (isForDriver) "⏰ Upcoming Scheduled Pickup (${ride.scheduledDateTimeText})" else "⏰ Your Scheduled Ride is Approaching"
        val body = if (isForDriver) {
            "Scheduled pickup for ${ride.riderName} at ${ride.pickup.name} ➔ ${ride.destination.name}. Fare: KES ${ride.estimatedFare.toInt()}"
        } else {
            "Your ride from ${ride.pickup.name} to ${ride.destination.name} is scheduled for ${ride.scheduledDateTimeText}. Driver dispatch is beginning."
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_DISPATCH)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notifId, notification)
        } catch (e: SecurityException) {
            // Permission check caught gracefully
        }
    }
}


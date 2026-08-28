package com.example.data.notification

import android.util.Log
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

/**
 * Firebase Cloud Messaging Service for handling incoming push notification messages
 * and refreshing device registration tokens in Firestore.
 */
class MtaaniFirebaseMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d("MtaaniFCM", "New FCM Device Token generated: $token")
        saveTokenToFirestore(token)
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        Log.d("MtaaniFCM", "Received FCM push payload: ${remoteMessage.data}")

        val type = remoteMessage.data["type"] ?: remoteMessage.notification?.title ?: ""
        val title = remoteMessage.notification?.title ?: remoteMessage.data["title"] ?: "MtaaniRide Update"
        val body = remoteMessage.notification?.body ?: remoteMessage.data["body"] ?: ""

        when {
            type.contains("DRIVER_ARRIVED", ignoreCase = true) || title.contains("Arrived", ignoreCase = true) -> {
                // Driver has arrived at pickup
                MtaaniNotificationService.initChannels(applicationContext)
            }
            type.contains("NEW_RIDE_OFFER", ignoreCase = true) || title.contains("New Ride", ignoreCase = true) -> {
                // New ride offer assigned to driver
                MtaaniNotificationService.initChannels(applicationContext)
            }
        }
    }

    private fun saveTokenToFirestore(token: String) {
        try {
            val db = FirebaseFirestore.getInstance()
            val data = mapOf(
                "fcmToken" to token,
                "updatedAt" to System.currentTimeMillis()
            )
            db.collection("fcm_tokens").document(token.takeLast(32))
                .set(data, SetOptions.merge())
                .addOnSuccessListener {
                    Log.d("MtaaniFCM", "Successfully recorded FCM token in Firestore")
                }
                .addOnFailureListener {
                    Log.w("MtaaniFCM", "Could not sync FCM token to Firestore", it)
                }
        } catch (e: Exception) {
            Log.e("MtaaniFCM", "Error saving FCM token", e)
        }
    }
}

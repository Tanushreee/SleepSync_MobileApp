package com.example.sleepsync.ui.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.sleepsync.DeviceActionManager
import com.example.sleepsync.R
import com.example.sleepsync.UserPrefs
import com.example.sleepsync.databinding.FragmentNotificationsBinding
import com.google.firebase.database.*
import kotlinx.coroutines.launch

class NotificationsFragment : Fragment(R.layout.fragment_notifications) {

    private var _binding: FragmentNotificationsBinding? = null
    private val binding get() = _binding!!

    private lateinit var database: DatabaseReference
    private lateinit var valueEventListener: ValueEventListener

    private var notificationSent = false

    companion object {
        private const val TAG = "NotificationsFragment"
        private const val DATABASE_URL = "https://sleepsync-auth-default-rtdb.firebaseio.com/"
        private const val CHANNEL_ID = "alerts_channel"
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentNotificationsBinding.bind(view)

        val babyName = UserPrefs.getName(requireContext())
        binding.pageTitle.text = "$babyName’s Alerts 🔔"

        createNotificationChannel()

        binding.emptyState.visibility = View.VISIBLE
        binding.emptyState.text = "Loading notifications..."
        binding.alertCard.visibility = View.GONE

        database = FirebaseDatabase
            .getInstance(DATABASE_URL)
            .getReference("devices")
            .child("crib1")

        valueEventListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val babyName = UserPrefs.getName(requireContext())

                val alert = snapshot.child("alert").getValue(Boolean::class.java) ?: false
                val message = snapshot.child("message").getValue(String::class.java) ?: "No alert"
                val peak = snapshot.child("peakToPeak").getValue(Long::class.java)?.toInt() ?: 0
                val timestamp = snapshot.child("timestamp").getValue(Long::class.java) ?: 0L

                Log.d(TAG, "alert=$alert message=$message peak=$peak")

                binding.pageTitle.text = "$babyName’s Alerts 🔔"

                if (message != "No alert") {
                    binding.alertCard.visibility = View.VISIBLE
                    binding.alertLabel.text = "RED ALERT"
                    binding.alertTitle.text = "$babyName is crying 😢"
                    binding.alertMessage.text = "$message\nSound level: $peak"
                    binding.alertTime.text = "Timestamp: $timestamp"
                    binding.emptyState.visibility = View.GONE

                    if (!notificationSent && alert) {
                        sendNotification(
                            "$babyName Alert",
                            "$babyName is crying 😢"
                        )
                        notificationSent = true
                        runCryDetectedAutomations()
                    }
                } else {
                    binding.alertCard.visibility = View.GONE
                    binding.emptyState.visibility = View.VISIBLE
                    binding.emptyState.text = "No alerts right now"
                    notificationSent = false
                }
            }

            override fun onCancelled(error: DatabaseError) {
                Log.e(TAG, "onCancelled: ${error.message}")
                binding.alertCard.visibility = View.GONE
                binding.emptyState.visibility = View.VISIBLE
                binding.emptyState.text = "Failed to load notifications"
            }
        }

        database.addValueEventListener(valueEventListener)

        binding.clearAlertButton.setOnClickListener {
            val updates = mapOf<String, Any>(
                "alert" to false,
                "message" to "No alert"
            )
            database.updateChildren(updates)
        }
    }

    private fun sendNotification(title: String, message: String) {
        val builder = NotificationCompat.Builder(requireContext(), CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)

        val manager =
            requireContext().getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        manager.notify(1, builder.build())
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "SleepSync alerts"
            }

            val manager =
                requireContext().getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun runCryDetectedAutomations() {
        val automationRef = FirebaseDatabase
            .getInstance(DATABASE_URL)
            .getReference("automations")
            .child("crib1")
            .child("onCryDetected")

        automationRef.get().addOnSuccessListener { snapshot ->
            val babyName = UserPrefs.getName(requireContext())

            val ledEnabled = snapshot.child("led/enabled").getValue(Boolean::class.java) ?: false
            val ledColor = snapshot.child("led/color").getValue(String::class.java) ?: "#d98eff"
            val ledBrightness = snapshot.child("led/brightness").getValue(Int::class.java) ?: 80

            val rockerEnabled =
                snapshot.child("rocker/enabled").getValue(Boolean::class.java) ?: false

            val audioEnabled =
                snapshot.child("audio/enabled").getValue(Boolean::class.java) ?: false

            viewLifecycleOwner.lifecycleScope.launch {
                val actions = mutableListOf<String>()

                if (audioEnabled) {
                    DeviceActionManager.setSpeaker(true)
                    actions += "music started"
                }

                if (rockerEnabled) {
                    DeviceActionManager.setRocker(
                        isOn = true,
                        speed = 180,
                        direction = "forward"
                    )
                    actions += "rocking started"
                }

                if (ledEnabled) {
                    DeviceActionManager.setLed(
                        isOn = true,
                        brightness = ledBrightness,
                        colorHex = ledColor
                    )
                    actions += "light started"
                }

                if (isAdded) {
                    val finalMessage = if (actions.isNotEmpty()) {
                        "$babyName is crying → ${actions.joinToString(" → ")}"
                    } else {
                        "$babyName is crying 😢"
                    }

                    binding.alertMessage.text = finalMessage
                    Toast.makeText(requireContext(), finalMessage, Toast.LENGTH_LONG).show()
                }
            }
        }.addOnFailureListener {
            if (isAdded) {
                Toast.makeText(
                    requireContext(),
                    "Failed to load automations",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        if (::valueEventListener.isInitialized) {
            database.removeEventListener(valueEventListener)
        }
        _binding = null
    }
}
package com.example.sleepsync

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationCompat
import androidx.lifecycle.lifecycleScope
import androidx.navigation.findNavController
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.setupActionBarWithNavController
import androidx.navigation.ui.setupWithNavController
import com.example.sleepsync.databinding.ActivityMainBinding
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.firebase.database.*
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    private lateinit var alertsRef: DatabaseReference
    private lateinit var alertsListener: ValueEventListener

    private lateinit var deviceAlertRef: DatabaseReference
    private lateinit var deviceAlertListener: ValueEventListener

    private var lastSeenAlertKey: String? = null

    companion object {
        private const val DATABASE_URL = "https://sleepsync-auth-default-rtdb.firebaseio.com/"
        private const val CHANNEL_ID = "alerts_channel"
        private const val PREFS_NAME = "SleepSyncPrefs"
        private const val KEY_MUSIC_TRACK = "music_track"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        createNotificationChannel()
        startGlobalAlertsListener()
        startDeviceAlertResetListener()

        val navView: BottomNavigationView = binding.navView
        val navController = findNavController(R.id.nav_host_fragment_activity_main)

        val appBarConfiguration = AppBarConfiguration(
            setOf(
                R.id.navigation_home,
                R.id.navigation_settings,
                R.id.navigation_notifications
            )
        )

        setupActionBarWithNavController(navController, appBarConfiguration)
        navView.setupWithNavController(navController)
    }

    private fun startGlobalAlertsListener() {
        alertsRef = FirebaseDatabase
            .getInstance(DATABASE_URL)
            .getReference("notifications")
            .child("alerts")

        alertsListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (!snapshot.exists()) return

                var newestKey: String? = null
                var newestMessage = "Baby is crying"

                for (child in snapshot.children) {
                    if (child.key == "placeholder") continue

                    newestKey = child.key
                    newestMessage = child.child("message")
                        .getValue(String::class.java) ?: "Baby is crying"
                }

                if (newestKey == null) return
                if (newestKey == lastSeenAlertKey) return

                FirebaseDatabase
                    .getInstance(DATABASE_URL)
                    .getReference("devices")
                    .child("crib1")
                    .child("babyDetectionEnabled")
                    .get()
                    .addOnSuccessListener { enabledSnapshot ->
                        val detectionEnabled =
                            enabledSnapshot.getValue(Boolean::class.java) ?: true

                        if (!detectionEnabled) return@addOnSuccessListener

                        lastSeenAlertKey = newestKey

                        val babyName = UserPrefs.getName(this@MainActivity)

                        sendNotification("$babyName Alert", newestMessage)
                        runCryDetectedAutomations(babyName)
                    }
            }

            override fun onCancelled(error: DatabaseError) {}
        }

        alertsRef.addValueEventListener(alertsListener)
    }

    private fun startDeviceAlertResetListener() {
        deviceAlertRef = FirebaseDatabase
            .getInstance(DATABASE_URL)
            .getReference("devices")
            .child("crib1")
            .child("alert")

        deviceAlertListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val alert = snapshot.getValue(Boolean::class.java) ?: false
                if (!alert) {
                    // reset so next cry triggers again
                    println("Resetting automation state")
                }
            }

            override fun onCancelled(error: DatabaseError) {}
        }

        deviceAlertRef.addValueEventListener(deviceAlertListener)
    }

    private fun runCryDetectedAutomations(babyName: String) {
        val automationRef = FirebaseDatabase
            .getInstance(DATABASE_URL)
            .getReference("automations")
            .child("crib1")
            .child("onCryDetected")

        automationRef.get().addOnSuccessListener { snapshot ->
            val ledEnabled = snapshot.child("led/enabled").getValue(Boolean::class.java) ?: false
            val ledColor = snapshot.child("led/color").getValue(String::class.java) ?: "#d98eff"
            val ledBrightness = snapshot.child("led/brightness").getValue(Int::class.java) ?: 80
            val rockerEnabled = snapshot.child("rocker/enabled").getValue(Boolean::class.java) ?: false
            val audioEnabled = snapshot.child("audio/enabled").getValue(Boolean::class.java) ?: false

            lifecycleScope.launch {
                val actions = mutableListOf<String>()

                if (audioEnabled) {
                    val savedTrack = getSharedPreferences(PREFS_NAME, 0)
                        .getInt(KEY_MUSIC_TRACK, 1)

                    DeviceActionManager.setSpeakerTrack(savedTrack)
                    DeviceActionManager.setSpeaker(true)
                    actions += "music started"
                }

                if (rockerEnabled) {
                    DeviceActionManager.setRocker(isOn = true)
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

                if (actions.isNotEmpty()) {
                    Toast.makeText(
                        this@MainActivity,
                        "$babyName is crying → ${actions.joinToString(" → ")}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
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
                getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun sendNotification(title: String, message: String) {
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)

        val manager =
            getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        manager.notify(System.currentTimeMillis().toInt(), builder.build())
    }

    override fun onDestroy() {
        super.onDestroy()

        if (::alertsRef.isInitialized && ::alertsListener.isInitialized) {
            alertsRef.removeEventListener(alertsListener)
        }

        if (::deviceAlertRef.isInitialized && ::deviceAlertListener.isInitialized) {
            deviceAlertRef.removeEventListener(deviceAlertListener)
        }
    }
}
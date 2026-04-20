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
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    private lateinit var alertsRef: DatabaseReference
    private lateinit var alertsListener: ValueEventListener

    private var latestSeenTimestamp: Long = 0L

    private var isSpeakerOn = false
    private var isRockerOn = false
    private var isLedOn = false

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

                var newestTimestamp = latestSeenTimestamp
                var newestMessage = "Baby is crying"
                var foundNewAlert = false

                for (child in snapshot.children) {
                    if (child.key == "placeholder") continue

                    val timestamp = child.child("timestamp").getValue(Long::class.java) ?: 0L
                    val message = child.child("message").getValue(String::class.java) ?: "Baby is crying"

                    if (timestamp > newestTimestamp) {
                        newestTimestamp = timestamp
                        newestMessage = message
                        foundNewAlert = true
                    }
                }

                if (foundNewAlert) {
                    latestSeenTimestamp = newestTimestamp

                    val babyName = UserPrefs.getName(this@MainActivity)

                    sendNotification(
                        "$babyName Alert",
                        newestMessage
                    )

                    runCryDetectedAutomations(babyName)
                }
            }

            override fun onCancelled(error: DatabaseError) {
            }
        }

        alertsRef.addValueEventListener(alertsListener)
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

                if (audioEnabled && !isSpeakerOn) {
                    val savedTrack = getSharedPreferences(PREFS_NAME, 0)
                        .getInt(KEY_MUSIC_TRACK, 1)

                    DeviceActionManager.setSpeakerTrack(savedTrack)
                    DeviceActionManager.setSpeaker(true)
                    isSpeakerOn = true
                    actions += "music started"
                }

                if (rockerEnabled && !isRockerOn) {
                    DeviceActionManager.setRocker(isOn = true)
                    isRockerOn = true
                    actions += "rocking started"
                }

                if (ledEnabled && !isLedOn) {
                    DeviceActionManager.setLed(
                        isOn = true,
                        brightness = ledBrightness,
                        colorHex = ledColor
                    )
                    isLedOn = true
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

    private fun resetAutomationState() {
        isSpeakerOn = false
        isRockerOn = false
        isLedOn = false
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
    }
}
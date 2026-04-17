package com.example.sleepsync.ui.settings

import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.SeekBar
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.example.sleepsync.DeviceActionManager
import com.example.sleepsync.R
import com.example.sleepsync.databinding.FragmentSettingsBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.net.URL

class SettingsFragment : Fragment(R.layout.fragment_settings) {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    private val DATABASE_URL = "https://sleepsync-auth-default-rtdb.firebaseio.com/"
    private var lastAlertState = false
    private var hasSeenInitialAlertValue = false
    private var isRestoringState = false

    companion object {
        private const val ESP32_URL = "http://172.20.10.5"
        private const val PREFS_NAME = "SleepSyncPrefs"

        private const val KEY_LED_ON = "led_is_on"
        private const val KEY_LED_BRIGHTNESS = "led_brightness"
        private const val KEY_LED_COLOR = "led_color"
        private const val KEY_AMBIENT_ON = "ambient_on"

        private const val KEY_MUSIC_ON = "music_on"
        private const val KEY_MUSIC_TRACK = "music_track"
    }

    private val colorOptions = listOf(
        "Purple",
        "Blue",
        "Pink",
        "White",
        "Warm White",
        "Red",
        "Green",
        "Soft Yellow"
    )

    private val musicTrackOptions = listOf(
        "You Are My Sunshine",
        "White Noise",
        "Piano Lullaby"
    )

    private val colorMap = mapOf(
        "Purple" to "#d98eff",
        "Blue" to "#6ec6ff",
        "Pink" to "#ff8cc8",
        "White" to "#ffffff",
        "Warm White" to "#ffdba8",
        "Soft Yellow" to "#fff3b0",
        "Red" to "#ff0000",
        "Green" to "#00ff00"
    )

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentSettingsBinding.bind(view)

        val prefs = requireContext().getSharedPreferences(PREFS_NAME, 0)

        val savedLedOn = prefs.getBoolean(KEY_LED_ON, true)
        val savedBrightness = prefs.getInt(KEY_LED_BRIGHTNESS, 80)
        val savedColorName = prefs.getString(KEY_LED_COLOR, "Purple") ?: "Purple"
        val savedAmbientOn = prefs.getBoolean(KEY_AMBIENT_ON, false)
        val savedMusicOn = prefs.getBoolean(KEY_MUSIC_ON, false)
        val savedMusicTrack = prefs.getInt(KEY_MUSIC_TRACK, 1)

        isRestoringState = true

        setupColorSpinner(savedColorName)
        setupMusicTrackSpinner(savedMusicTrack)

        binding.lightSwitch.isChecked = savedLedOn
        binding.ambientSwitch.isChecked = savedAmbientOn
        binding.brightness.progress = savedBrightness
        binding.brightness.isEnabled = savedLedOn
        binding.colorSpinner.isEnabled = savedLedOn
        binding.musicSwitch.isChecked = savedMusicOn

        isRestoringState = false

        startAutomationListener()

        binding.lightSwitch.setOnCheckedChangeListener { _, isChecked ->
            if (isRestoringState) return@setOnCheckedChangeListener

            binding.brightness.isEnabled = isChecked
            binding.colorSpinner.isEnabled = isChecked

            prefs.edit()
                .putBoolean(KEY_LED_ON, isChecked)
                .apply()

            sendLedSettingsToEsp32(
                isOn = isChecked,
                brightness = binding.brightness.progress,
                colorHex = getSelectedColorHex()
            )
        }

        binding.ambientSwitch.setOnCheckedChangeListener { _, isChecked ->
            if (isRestoringState) return@setOnCheckedChangeListener

            prefs.edit()
                .putBoolean(KEY_AMBIENT_ON, isChecked)
                .apply()

            sendLedSettingsToEsp32(
                isOn = binding.lightSwitch.isChecked,
                brightness = binding.brightness.progress,
                colorHex = getSelectedColorHex()
            )
        }

        binding.brightness.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                prefs.edit()
                    .putInt(KEY_LED_BRIGHTNESS, progress)
                    .apply()
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {}

            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                if (isRestoringState) return

                sendLedSettingsToEsp32(
                    isOn = binding.lightSwitch.isChecked,
                    brightness = binding.brightness.progress,
                    colorHex = getSelectedColorHex()
                )
            }
        })

        binding.musicSwitch.setOnCheckedChangeListener { _, isChecked ->
            if (isRestoringState) return@setOnCheckedChangeListener

            prefs.edit()
                .putBoolean(KEY_MUSIC_ON, isChecked)
                .apply()

            lifecycleScope.launch {
                val result = DeviceActionManager.setSpeaker(isChecked)
                if (isAdded) {
                    Toast.makeText(requireContext(), result, Toast.LENGTH_SHORT).show()
                }
            }
        }

        binding.logoutButton.setOnClickListener {
            FirebaseAuth.getInstance().signOut()
            Toast.makeText(requireContext(), "Logged out", Toast.LENGTH_SHORT).show()
            findNavController().navigate(R.id.loginFragment)
        }
    }

    private fun setupMusicTrackSpinner(savedTrack: Int) {
        val adapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_spinner_item,
            musicTrackOptions
        )
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        binding.musicTrackSpinner.adapter = adapter

        val savedIndex = (savedTrack - 1).coerceIn(0, musicTrackOptions.size - 1)
        binding.musicTrackSpinner.setSelection(savedIndex)

        binding.musicTrackSpinner.onItemSelectedListener =
            object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(
                    parent: AdapterView<*>?,
                    view: View?,
                    position: Int,
                    id: Long
                ) {
                    if (isRestoringState) return

                    val track = position + 1

                    requireContext()
                        .getSharedPreferences(PREFS_NAME, 0)
                        .edit()
                        .putInt(KEY_MUSIC_TRACK, track)
                        .apply()

                    lifecycleScope.launch {
                        DeviceActionManager.setSpeakerTrack(track)

                        if (binding.musicSwitch.isChecked) {
                            DeviceActionManager.setSpeaker(true)
                        }
                    }
                }

                override fun onNothingSelected(parent: AdapterView<*>?) {}
            }
    }

    private fun setupColorSpinner(savedColorName: String) {
        val adapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_spinner_item,
            colorOptions
        )
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        binding.colorSpinner.adapter = adapter

        val savedIndex = colorOptions.indexOf(savedColorName).takeIf { it >= 0 } ?: 0
        binding.colorSpinner.setSelection(savedIndex)

        binding.colorSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long
            ) {
                if (isRestoringState) return

                val selectedColorName = colorOptions[position]

                requireContext()
                    .getSharedPreferences(PREFS_NAME, 0)
                    .edit()
                    .putString(KEY_LED_COLOR, selectedColorName)
                    .apply()

                if (_binding != null) {
                    sendLedSettingsToEsp32(
                        isOn = binding.lightSwitch.isChecked,
                        brightness = binding.brightness.progress,
                        colorHex = getSelectedColorHex()
                    )
                }
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    private fun getSelectedColorHex(): String {
        val selectedName = binding.colorSpinner.selectedItem?.toString() ?: "Purple"
        return colorMap[selectedName] ?: "#d98eff"
    }

    private fun sendLedSettingsToEsp32(isOn: Boolean, brightness: Int, colorHex: String) {
        lifecycleScope.launch {
            val message = withContext(Dispatchers.IO) {
                try {
                    val urlString = if (!isOn) {
                        "$ESP32_URL/led/set?mode=off"
                    } else {
                        val encodedColor = URLEncoder.encode(colorHex, "UTF-8")
                        val mode = if (binding.ambientSwitch.isChecked) "ambient" else "indefinite"
                        "$ESP32_URL/led/set?color=$encodedColor&brightness=$brightness&mode=$mode"
                    }

                    val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 5000
                        readTimeout = 5000
                    }

                    val code = connection.responseCode
                    connection.disconnect()

                    if (code in 200..299) {
                        "Saved to ESP32"
                    } else {
                        "ESP32 request failed: HTTP $code"
                    }
                } catch (e: Exception) {
                    "Error: ${e.localizedMessage ?: "Unknown error"}"
                }
            }

            if (isAdded) {
                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun startAutomationListener() {
        val dbRef = FirebaseDatabase
            .getInstance(DATABASE_URL)
            .getReference("devices")
            .child("crib1")

        dbRef.child("alert").addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val alert = snapshot.getValue(Boolean::class.java) ?: false

                if (!hasSeenInitialAlertValue) {
                    hasSeenInitialAlertValue = true
                    lastAlertState = alert
                    return
                }

                if (alert && !lastAlertState) {
                    runCryDetectedAutomations()
                }

                lastAlertState = alert
            }

            override fun onCancelled(error: DatabaseError) {
                if (isAdded) {
                    Toast.makeText(
                        requireContext(),
                        "Automation listener failed: ${error.message}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        })
    }

    private fun runCryDetectedAutomations() {
        val automationRef = FirebaseDatabase
            .getInstance(DATABASE_URL)
            .getReference("automations")
            .child("crib1")
            .child("onCryDetected")

        automationRef.get().addOnSuccessListener { snapshot ->
            val ledEnabled =
                snapshot.child("led/enabled").getValue(Boolean::class.java) ?: false

            val rockerEnabled =
                snapshot.child("rocker/enabled").getValue(Boolean::class.java) ?: false

            val audioEnabled =
                snapshot.child("audio/enabled").getValue(Boolean::class.java) ?: false

            lifecycleScope.launch {
                if (ledEnabled) {
                    DeviceActionManager.setLed(
                        isOn = true,
                        brightness = binding.brightness.progress,
                        colorHex = getSelectedColorHex()
                    )
                }

                if (rockerEnabled) {
                    DeviceActionManager.setRocker(
                        isOn = true,
                        speed = 180,
                        direction = "forward"
                    )
                }

                if (audioEnabled) {
                    val savedTrack = requireContext()
                        .getSharedPreferences(PREFS_NAME, 0)
                        .getInt(KEY_MUSIC_TRACK, 1)

                    DeviceActionManager.setSpeakerTrack(savedTrack)
                    DeviceActionManager.setSpeaker(true)
                }
            }
        }.addOnFailureListener { e ->
            if (isAdded) {
                Toast.makeText(
                    requireContext(),
                    "Failed to run automations: ${e.localizedMessage}",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
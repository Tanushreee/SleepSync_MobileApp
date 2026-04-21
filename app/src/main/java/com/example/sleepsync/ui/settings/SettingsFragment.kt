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
import com.example.sleepsync.UserPrefs
import com.example.sleepsync.databinding.FragmentSettingsBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.launch

class SettingsFragment : Fragment(R.layout.fragment_settings) {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    private val databaseUrl = "https://sleepsync-auth-default-rtdb.firebaseio.com/"

    private var lastAlertState = false
    private var hasSeenInitialAlertValue = false
    private var isRestoringState = false

    companion object {
        private const val PREFS_NAME = "SleepSyncPrefs"
        private const val KEY_LED_ON = "led_is_on"
        private const val KEY_LED_BRIGHTNESS = "led_brightness"
        private const val KEY_LED_COLOR = "led_color"
        private const val KEY_AMBIENT_ON = "ambient_on"
        private const val KEY_MUSIC_ON = "music_on"
        private const val KEY_MUSIC_TRACK = "music_track"
        private const val KEY_MUSIC_VOLUME = "music_volume"
        private const val KEY_ROCKER_ON = "rocker_on"
        private const val KEY_BABY_DETECTION_ON = "baby_detection_on"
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
        "Piano Lullaby",
        "Twinkle Twinkle Little Star"
    )

    private val colorMap = mapOf(
        "Purple" to "#d98eff",
        "Blue" to "#6ec6ff",
        "Pink" to "#ff8cc8",
        "White" to "#ffffff",
        "Warm White" to "#ffdba8",
        "Red" to "#ff0000",
        "Green" to "#00ff00",
        "Soft Yellow" to "#fff3b0"
    )

    private lateinit var devicesRef: DatabaseReference
    private lateinit var alertListener: ValueEventListener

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
        val savedMusicVolume = prefs.getInt(KEY_MUSIC_VOLUME, 30)
        val savedRockerOn = prefs.getBoolean(KEY_ROCKER_ON, false)
        val savedBabyDetectionOn = prefs.getBoolean(KEY_BABY_DETECTION_ON, true)

        DeviceActionManager.initializeState(
            ledOn = savedLedOn,
            musicOn = savedMusicOn,
            rockerOn = savedRockerOn,
            musicVolume = savedMusicVolume
        )

        isRestoringState = true

        setupColorSpinner(savedColorName)
        setupMusicTrackSpinner(savedMusicTrack)

        binding.lightSwitch.isChecked = savedLedOn
        binding.ambientSwitch.isChecked = savedAmbientOn
        binding.brightness.progress = savedBrightness
        binding.brightness.isEnabled = savedLedOn
        binding.colorSpinner.isEnabled = savedLedOn
        binding.musicSwitch.isChecked = savedMusicOn
        binding.musicVolume.progress = savedMusicVolume
        binding.rockerSwitch.isChecked = savedRockerOn
        binding.babyDetectionSwitch.isChecked = savedBabyDetectionOn
        binding.email.setText(FirebaseAuth.getInstance().currentUser?.email ?: "")

        FirebaseDatabase
            .getInstance(databaseUrl)
            .getReference("devices")
            .child("crib1")
            .child("babyDetectionEnabled")
            .setValue(savedBabyDetectionOn)

        listenForBabyName { name ->
            if (_binding == null) return@listenForBabyName
            binding.babyNameInput.setText(name)
            binding.settingsTitle.text = "$name’s Settings ⚙️"
            UserPrefs.saveName(requireContext(), name)
        }

        isRestoringState = false

        viewLifecycleOwner.lifecycleScope.launchWhenStarted {
            DeviceActionManager.uiState.collect { state ->
                if (_binding == null) return@collect

                isRestoringState = true

                binding.lightSwitch.isChecked = state.ledOn
                binding.musicSwitch.isChecked = state.musicOn
                binding.rockerSwitch.isChecked = state.rockerOn
                binding.musicVolume.progress = state.musicVolume

                binding.brightness.isEnabled = state.ledOn
                binding.colorSpinner.isEnabled = state.ledOn

                isRestoringState = false
            }
        }

        startAutomationListener()

        binding.saveNameButton.setOnClickListener {
            val name = binding.babyNameInput.text.toString().trim()
            if (name.isNotEmpty()) {
                saveBabyName(name)
                UserPrefs.saveName(requireContext(), name)
                binding.settingsTitle.text = "$name’s Settings ⚙️"
                Toast.makeText(requireContext(), "Saved!", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(requireContext(), "Enter a name", Toast.LENGTH_SHORT).show()
            }
        }

        binding.babyDetectionSwitch.setOnCheckedChangeListener { _, isChecked ->
            if (isRestoringState) return@setOnCheckedChangeListener

            prefs.edit()
                .putBoolean(KEY_BABY_DETECTION_ON, isChecked)
                .apply()

            FirebaseDatabase
                .getInstance(databaseUrl)
                .getReference("devices")
                .child("crib1")
                .child("babyDetectionEnabled")
                .setValue(isChecked)

            Toast.makeText(
                requireContext(),
                if (isChecked) "Baby detection alarm enabled" else "Baby detection alarm disabled",
                Toast.LENGTH_SHORT
            ).show()
        }

        binding.lightSwitch.setOnCheckedChangeListener { _, isChecked ->
            if (isRestoringState) return@setOnCheckedChangeListener

            binding.brightness.isEnabled = isChecked
            binding.colorSpinner.isEnabled = isChecked

            prefs.edit()
                .putBoolean(KEY_LED_ON, isChecked)
                .apply()

            lifecycleScope.launch {
                val result = DeviceActionManager.setLed(
                    isOn = isChecked,
                    brightness = binding.brightness.progress,
                    colorHex = getSelectedColorHex(),
                    ambientMode = binding.ambientSwitch.isChecked
                )

                if (isAdded) {
                    Toast.makeText(requireContext(), result, Toast.LENGTH_SHORT).show()
                }
            }
        }

        binding.ambientSwitch.setOnCheckedChangeListener { _, isChecked ->
            if (isRestoringState) return@setOnCheckedChangeListener

            prefs.edit()
                .putBoolean(KEY_AMBIENT_ON, isChecked)
                .apply()

            lifecycleScope.launch {
                val result = DeviceActionManager.setLed(
                    isOn = binding.lightSwitch.isChecked,
                    brightness = binding.brightness.progress,
                    colorHex = getSelectedColorHex(),
                    ambientMode = isChecked
                )

                if (isAdded) {
                    Toast.makeText(requireContext(), result, Toast.LENGTH_SHORT).show()
                }
            }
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

                lifecycleScope.launch {
                    val result = DeviceActionManager.setLed(
                        isOn = binding.lightSwitch.isChecked,
                        brightness = binding.brightness.progress,
                        colorHex = getSelectedColorHex(),
                        ambientMode = binding.ambientSwitch.isChecked
                    )

                    if (isAdded) {
                        Toast.makeText(requireContext(), result, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        })

        binding.musicSwitch.setOnCheckedChangeListener { _, isChecked ->
            if (isRestoringState) return@setOnCheckedChangeListener

            prefs.edit()
                .putBoolean(KEY_MUSIC_ON, isChecked)
                .apply()

            lifecycleScope.launch {
                if (isChecked) {
                    val volume = prefs.getInt(KEY_MUSIC_VOLUME, 30)
                    val track = prefs.getInt(KEY_MUSIC_TRACK, 1)

                    DeviceActionManager.setSpeakerTrack(track)
                    DeviceActionManager.setSpeakerVolume(volume)
                }

                val result = DeviceActionManager.setSpeaker(isChecked)

                if (isAdded) {
                    Toast.makeText(requireContext(), result, Toast.LENGTH_SHORT).show()
                }
            }
        }

        binding.musicVolume.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                prefs.edit()
                    .putInt(KEY_MUSIC_VOLUME, progress)
                    .apply()
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {}

            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                if (isRestoringState) return

                lifecycleScope.launch {
                    val volume = binding.musicVolume.progress
                    val result = DeviceActionManager.setSpeakerVolume(volume)

                    if (binding.musicSwitch.isChecked) {
                        DeviceActionManager.setSpeakerTrack(
                            prefs.getInt(KEY_MUSIC_TRACK, 1)
                        )
                        DeviceActionManager.setSpeakerVolume(volume)
                        DeviceActionManager.setSpeaker(true)
                    }

                    if (isAdded) {
                        Toast.makeText(requireContext(), result, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        })

        binding.rockerSwitch.setOnCheckedChangeListener { _, isChecked ->
            if (isRestoringState) return@setOnCheckedChangeListener

            prefs.edit()
                .putBoolean(KEY_ROCKER_ON, isChecked)
                .apply()

            lifecycleScope.launch {
                val result = DeviceActionManager.setRocker(isOn = isChecked)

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

    private fun saveBabyName(name: String) {
        val userId = FirebaseAuth.getInstance().currentUser?.uid ?: return

        FirebaseDatabase
            .getInstance(databaseUrl)
            .getReference("users")
            .child(userId)
            .child("babyName")
            .setValue(name)
    }

    private fun listenForBabyName(onNameChanged: (String) -> Unit) {
        val userId = FirebaseAuth.getInstance().currentUser?.uid ?: return

        FirebaseDatabase
            .getInstance(databaseUrl)
            .getReference("users")
            .child(userId)
            .child("babyName")
            .addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val name = snapshot.getValue(String::class.java) ?: "Baby"
                    onNameChanged(name)
                }

                override fun onCancelled(error: DatabaseError) {}
            })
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
                        val volume = requireContext()
                            .getSharedPreferences(PREFS_NAME, 0)
                            .getInt(KEY_MUSIC_VOLUME, 30)

                        DeviceActionManager.setSpeakerTrack(track)
                        DeviceActionManager.setSpeakerVolume(volume)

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

                lifecycleScope.launch {
                    val result = DeviceActionManager.setLed(
                        isOn = binding.lightSwitch.isChecked,
                        brightness = binding.brightness.progress,
                        colorHex = getSelectedColorHex(),
                        ambientMode = binding.ambientSwitch.isChecked
                    )

                    if (isAdded) {
                        Toast.makeText(requireContext(), result, Toast.LENGTH_SHORT).show()
                    }
                }
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    private fun getSelectedColorHex(): String {
        val selectedName = binding.colorSpinner.selectedItem?.toString() ?: "Purple"
        return colorMap[selectedName] ?: "#d98eff"
    }

    private fun startAutomationListener() {
        devicesRef = FirebaseDatabase
            .getInstance(databaseUrl)
            .getReference("devices")
            .child("crib1")

        alertListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val alert = snapshot.child("alert").getValue(Boolean::class.java) ?: false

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
        }

        devicesRef.child("alert").addValueEventListener(alertListener)
    }

    private fun runCryDetectedAutomations() {
        val automationRef = FirebaseDatabase
            .getInstance(databaseUrl)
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
                val prefs = requireContext().getSharedPreferences(PREFS_NAME, 0)

                if (ledEnabled) {
                    DeviceActionManager.setLed(
                        isOn = true,
                        brightness = binding.brightness.progress,
                        colorHex = getSelectedColorHex(),
                        ambientMode = binding.ambientSwitch.isChecked
                    )

                    prefs.edit()
                        .putBoolean(KEY_LED_ON, true)
                        .apply()
                }

                if (rockerEnabled) {
                    DeviceActionManager.setRocker(isOn = true)

                    prefs.edit()
                        .putBoolean(KEY_ROCKER_ON, true)
                        .apply()
                }

                if (audioEnabled) {
                    val savedTrack = prefs.getInt(KEY_MUSIC_TRACK, 1)
                    val savedVolume = prefs.getInt(KEY_MUSIC_VOLUME, 30)

                    DeviceActionManager.setSpeakerTrack(savedTrack)
                    DeviceActionManager.setSpeakerVolume(savedVolume)
                    DeviceActionManager.setSpeaker(true)

                    prefs.edit()
                        .putBoolean(KEY_MUSIC_ON, true)
                        .apply()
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
        if (::alertListener.isInitialized && ::devicesRef.isInitialized) {
            devicesRef.child("alert").removeEventListener(alertListener)
        }
        _binding = null
    }
}
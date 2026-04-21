package com.example.sleepsync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.net.URL

object DeviceActionManager {

    private const val ESP32_URL = "http://172.20.10.5"
    // private const val ESP32_URL = "http://172.20.10.2"

    data class DeviceUiState(
        val ledOn: Boolean = false,
        val musicOn: Boolean = false,
        val rockerOn: Boolean = false,
        val musicVolume: Int = 30,
        val ledBrightness: Int = 80,
        val rockerSpeedPercent: Int = 100
    )

    private val _uiState = MutableStateFlow(DeviceUiState())
    val uiState: StateFlow<DeviceUiState> = _uiState

    fun initializeState(
        ledOn: Boolean,
        musicOn: Boolean,
        rockerOn: Boolean,
        musicVolume: Int,
        ledBrightness: Int = 80,
        rockerSpeedPercent: Int = 100
    ) {
        _uiState.value = DeviceUiState(
            ledOn = ledOn,
            musicOn = musicOn,
            rockerOn = rockerOn,
            musicVolume = musicVolume,
            ledBrightness = ledBrightness,
            rockerSpeedPercent = rockerSpeedPercent
        )
    }

    private fun updateLedState(isOn: Boolean, brightness: Int? = null) {
        _uiState.value = _uiState.value.copy(
            ledOn = isOn,
            ledBrightness = brightness ?: _uiState.value.ledBrightness
        )
    }

    private fun updateMusicState(isOn: Boolean) {
        _uiState.value = _uiState.value.copy(musicOn = isOn)
    }

    private fun updateRockerState(isOn: Boolean, speedPercent: Int? = null) {
        _uiState.value = _uiState.value.copy(
            rockerOn = isOn,
            rockerSpeedPercent = speedPercent ?: _uiState.value.rockerSpeedPercent
        )
    }

    private fun updateMusicVolumeState(volume: Int) {
        _uiState.value = _uiState.value.copy(musicVolume = volume)
    }

    private fun sendGet(urlString: String): String {
        val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 5000
            readTimeout = 5000
        }

        return try {
            val code = connection.responseCode
            if (code in 200..299) {
                "Success"
            } else {
                "Failed: HTTP $code"
            }
        } finally {
            connection.disconnect()
        }
    }

    suspend fun setLed(
        isOn: Boolean,
        brightness: Int,
        colorHex: String,
        ambientMode: Boolean = false
    ): String = withContext(Dispatchers.IO) {
        try {
            val safeBrightness = brightness.coerceIn(0, 100)

            val urlString = if (!isOn) {
                "$ESP32_URL/led/set?mode=off"
            } else {
                val encodedColor = URLEncoder.encode(colorHex, "UTF-8")
                val mode = if (ambientMode) "ambient" else "indefinite"
                "$ESP32_URL/led/set?color=$encodedColor&brightness=$safeBrightness&mode=$mode"
            }

            val result = "LED: ${sendGet(urlString)}"

            if (result.contains("Success")) {
                updateLedState(isOn, safeBrightness)
            }

            result
        } catch (e: Exception) {
            "LED error: ${e.localizedMessage ?: "Unknown error"}"
        }
    }

    suspend fun setRocker(
        isOn: Boolean,
        speedPercent: Int = _uiState.value.rockerSpeedPercent
    ): String = withContext(Dispatchers.IO) {
        try {
            val safePercent = speedPercent.coerceIn(0, 100)
            val speed255 = ((safePercent / 100.0) * 255).toInt().coerceIn(0, 255)

            val url = if (isOn) {
                "$ESP32_URL/motor/set?state=on&speed=$speed255"
            } else {
                "$ESP32_URL/motor/set?state=off"
            }

            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 5000
            }

            val code = connection.responseCode
            connection.disconnect()

            if (code in 200..299) {
                updateRockerState(isOn, safePercent)
                "Rocker updated"
            } else {
                "ESP32 request failed: HTTP $code"
            }

        } catch (e: Exception) {
            "Error: ${e.localizedMessage ?: "Unknown error"}"
        }
    }

    suspend fun setSpeaker(isOn: Boolean): String = withContext(Dispatchers.IO) {
        try {
            val endpoint = if (isOn) "play" else "stop"
            val urlString = "$ESP32_URL/speaker/$endpoint"
            val result = "Speaker: ${sendGet(urlString)}"

            if (result.contains("Success")) {
                updateMusicState(isOn)
            }

            result
        } catch (e: Exception) {
            "Speaker error: ${e.localizedMessage ?: "Unknown error"}"
        }
    }

    suspend fun setSpeakerVolume(volume: Int): String = withContext(Dispatchers.IO) {
        try {
            val safeVolume = volume.coerceIn(0, 30)
            val result = sendGet("$ESP32_URL/speaker/volume?value=$safeVolume")

            if (result.contains("Success")) {
                updateMusicVolumeState(safeVolume)
            }

            "Speaker volume: $result"
        } catch (e: Exception) {
            "Speaker volume error: ${e.localizedMessage ?: "Unknown error"}"
        }
    }

    suspend fun setSpeakerTrack(track: Int): String = withContext(Dispatchers.IO) {
        try {
            val urlString = "$ESP32_URL/speaker/track?track=$track"
            "Speaker track: ${sendGet(urlString)}"
        } catch (e: Exception) {
            "Speaker track error: ${e.localizedMessage ?: "Unknown error"}"
        }
    }
}
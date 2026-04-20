package com.example.sleepsync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.net.URL

object DeviceActionManager {

    private const val ESP32_URL = "http://172.20.10.5" // Roa'a's Link
    //private const val ESP32_URL = "http://172.20.10.2" // Mary's Link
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
        colorHex: String
    ): String = withContext(Dispatchers.IO) {
        try {
            val urlString = if (!isOn) {
                "$ESP32_URL/led/set?mode=off"
            } else {
                val encodedColor = URLEncoder.encode(colorHex, "UTF-8")
                "$ESP32_URL/led/set?color=$encodedColor&brightness=$brightness&mode=indefinite"
            }
            "LED: ${sendGet(urlString)}"
        } catch (e: Exception) {
            "LED error: ${e.localizedMessage ?: "Unknown error"}"
        }
    }

    suspend fun setRocker(isOn: Boolean): String {
        return withContext(Dispatchers.IO) {
            try {
                val url = if (isOn) {
                    "$ESP32_URL/motor/set?state=on"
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

                if (code in 200..299) "Rocker updated"
                else "ESP32 request failed: HTTP $code"

            } catch (e: Exception) {
                "Error: ${e.localizedMessage ?: "Unknown error"}"
            }
        }
    }

    suspend fun setSpeaker(isOn: Boolean): String = withContext(Dispatchers.IO) {
        try {
            val endpoint = if (isOn) "play" else "stop"
            val urlString = "$ESP32_URL/speaker/$endpoint"
            "Speaker: ${sendGet(urlString)}"
        } catch (e: Exception) {
            "Speaker error: ${e.localizedMessage ?: "Unknown error"}"
        }
    }

    suspend fun runCryDetectedActions(): List<String> = withContext(Dispatchers.IO) {
        listOf(
            setSpeaker(true),
            setLed(
                isOn = true,
                brightness = 80,
                colorHex = "#d98eff"
            ),
            setRocker(
                isOn = true,
            )
        )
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
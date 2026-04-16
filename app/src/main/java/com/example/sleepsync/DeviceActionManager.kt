package com.example.sleepsync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.net.URL

object DeviceActionManager {

    private const val ESP32_URL = "http://172.20.10.5"

    // 🔵 LED CONTROL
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

            val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 5000
            }

            val code = connection.responseCode
            connection.disconnect()

            if (code in 200..299) {
                "LED success"
            } else {
                "LED failed: HTTP $code"
            }

        } catch (e: Exception) {
            "LED error: ${e.localizedMessage}"
        }
    }

    // 🔵 ROCKER CONTROL
    suspend fun startRocker(durationSeconds: Int): String = withContext(Dispatchers.IO) {
        try {
            val urlString = "$ESP32_URL/rocker/start?duration=$durationSeconds"

            val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 5000
            }

            val code = connection.responseCode
            connection.disconnect()

            if (code in 200..299) {
                "Rocker success"
            } else {
                "Rocker failed: HTTP $code"
            }

        } catch (e: Exception) {
            "Rocker error: ${e.localizedMessage}"
        }
    }

    // 🔵 AUDIO (you can hook this later)
    suspend fun playAudio(track: String): String = withContext(Dispatchers.IO) {
        try {
            val urlString = "$ESP32_URL/audio/play?track=$track"

            val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 5000
            }

            val code = connection.responseCode
            connection.disconnect()

            if (code in 200..299) {
                "Audio success"
            } else {
                "Audio failed: HTTP $code"
            }

        } catch (e: Exception) {
            "Audio error: ${e.localizedMessage}"
        }
    }
}
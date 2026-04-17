package com.example.sleepsync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.net.URL

object DeviceActionManager {

    private const val ESP32_URL = "http://172.20.10.5"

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

    suspend fun setRocker(
        isOn: Boolean,
        speed: Int = 200,
        direction: String = "forward"
    ): String = withContext(Dispatchers.IO) {
        try {
            val state = if (isOn) "on" else "off"
            val safeSpeed = speed.coerceIn(0, 255)
            val safeDirection = if (direction == "reverse") "reverse" else "forward"

            val urlString =
                "$ESP32_URL/motor/set?state=$state&direction=$safeDirection&speed=$safeSpeed"

            "Rocker: ${sendGet(urlString)}"
        } catch (e: Exception) {
            "Rocker error: ${e.localizedMessage ?: "Unknown error"}"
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
                speed = 180,
                direction = "forward"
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
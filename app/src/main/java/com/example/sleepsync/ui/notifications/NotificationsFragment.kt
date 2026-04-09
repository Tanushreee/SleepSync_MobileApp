package com.example.sleepsync.ui.notifications

import android.os.Bundle
import android.util.Log
import android.view.View
import androidx.fragment.app.Fragment
import com.example.sleepsync.R
import com.example.sleepsync.databinding.FragmentNotificationsBinding
import com.google.firebase.database.*

class NotificationsFragment : Fragment(R.layout.fragment_notifications) {

    private var _binding: FragmentNotificationsBinding? = null
    private val binding get() = _binding!!

    private lateinit var database: DatabaseReference
    private lateinit var valueEventListener: ValueEventListener

    companion object {
        private const val TAG = "NotificationsFragment"
        private const val DATABASE_URL = "https://sleepsync-auth-default-rtdb.firebaseio.com/"
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentNotificationsBinding.bind(view)

        Log.e(TAG, "onViewCreated started")

        binding.emptyState.visibility = View.VISIBLE
        binding.emptyState.text = "Loading notifications..."
        binding.alertCard.visibility = View.GONE

        database = FirebaseDatabase
            .getInstance(DATABASE_URL)
            .getReference("devices")
            .child("crib1")

        Log.e(TAG, "Database reference created")

        valueEventListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                Log.e(TAG, "onDataChange fired")
                Log.e(TAG, "snapshot exists = ${snapshot.exists()}")
                Log.e(TAG, "snapshot value = ${snapshot.value}")

                val alert = snapshot.child("alert").getValue(Boolean::class.java) ?: false
                val message = snapshot.child("message").getValue(String::class.java) ?: "No alert"
                val soundLevel = snapshot.child("soundLevel").getValue(Long::class.java)?.toInt() ?: 0
                val loudHits = snapshot.child("loudHits").getValue(Long::class.java)?.toInt() ?: 0
                val totalSamples = snapshot.child("totalSamples").getValue(Long::class.java)?.toInt() ?: 0
                val timestamp = snapshot.child("timestamp").getValue(Long::class.java) ?: 0L

                Log.e(TAG, "alert = $alert")
                Log.e(TAG, "message = $message")
                Log.e(TAG, "soundLevel = $soundLevel")
                Log.e(TAG, "loudHits = $loudHits")
                Log.e(TAG, "totalSamples = $totalSamples")
                Log.e(TAG, "timestamp = $timestamp")

                if (alert) {
                    binding.alertCard.visibility = View.VISIBLE
                    binding.alertTitle.text = "Crying detected"
                    binding.alertMessage.text =
                        "$message\nSound level: $soundLevel\nLoud hits: $loudHits / $totalSamples"
                    binding.alertTime.text = "Timestamp: $timestamp"
                    binding.emptyState.visibility = View.GONE
                } else {
                    binding.alertCard.visibility = View.GONE
                    binding.emptyState.visibility = View.VISIBLE
                    binding.emptyState.text = "No alerts right now"
                }
            }

            override fun onCancelled(error: DatabaseError) {
                Log.e(TAG, "onCancelled: ${error.message}")
                binding.alertCard.visibility = View.GONE
                binding.emptyState.visibility = View.VISIBLE
                binding.emptyState.text = "Failed to load notifications: ${error.message}"
            }
        }

        database.addValueEventListener(valueEventListener)
        Log.e(TAG, "Listener attached")

        binding.clearAlertButton.setOnClickListener {
            Log.e(TAG, "Clear button pressed")
            val updates = mapOf<String, Any>(
                "alert" to false,
                "message" to "No alert"
            )
            database.updateChildren(updates)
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
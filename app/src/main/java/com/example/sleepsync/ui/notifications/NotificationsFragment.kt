package com.example.sleepsync.ui.notifications

import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.example.sleepsync.R
import com.example.sleepsync.UserPrefs
import com.example.sleepsync.databinding.FragmentNotificationsBinding
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

class NotificationsFragment : Fragment(R.layout.fragment_notifications) {

    private var _binding: FragmentNotificationsBinding? = null
    private val binding get() = _binding!!

    private lateinit var alertsRef: DatabaseReference
    private lateinit var valueEventListener: ValueEventListener

    companion object {
        private const val TAG = "NotificationsFragment"
        private const val DATABASE_URL = "https://sleepsync-auth-default-rtdb.firebaseio.com/"
    }

    data class AlertItem(
        val title: String,
        val message: String,
        val peakToPeak: Int,
        val soundLevel: Int,
        val timestamp: Long,
        val eventNumber: Int
    )

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentNotificationsBinding.bind(view)

        val babyName = UserPrefs.getName(requireContext())
        binding.pageTitle.text = "$babyName’s Alerts 🔔"

        binding.emptyState.visibility = View.VISIBLE
        binding.emptyState.text = "Loading notifications..."
        binding.notificationsContainer.visibility = View.GONE

        alertsRef = FirebaseDatabase
            .getInstance(DATABASE_URL)
            .getReference("notifications")
            .child("alerts")

        valueEventListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (_binding == null) return

                val currentBabyName = UserPrefs.getName(requireContext())
                binding.pageTitle.text = "$currentBabyName’s Alerts 🔔"

                if (!snapshot.exists()) {
                    showEmptyState("No alerts yet")
                    return
                }

                val alerts = mutableListOf<AlertItem>()

                for (child in snapshot.children) {
                    if (child.key == "placeholder") continue

                    val title = child.child("title").getValue(String::class.java) ?: "Crying detected"
                    val message = child.child("message").getValue(String::class.java) ?: "Baby is crying"
                    val peakToPeak = child.child("peakToPeak").getValue(Long::class.java)?.toInt() ?: 0
                    val soundLevel = child.child("soundLevel").getValue(Long::class.java)?.toInt() ?: 0
                    val timestamp = child.child("timestamp").getValue(Long::class.java) ?: 0L
                    val eventNumber = child.child("eventNumber").getValue(Long::class.java)?.toInt() ?: 0

                    alerts.add(
                        AlertItem(
                            title = title,
                            message = message,
                            peakToPeak = peakToPeak,
                            soundLevel = soundLevel,
                            timestamp = timestamp,
                            eventNumber = eventNumber
                        )
                    )
                }

                if (alerts.isEmpty()) {
                    showEmptyState("No alerts yet")
                    return
                }

                val sortedAlerts = alerts.sortedByDescending { it.timestamp }

                Log.d(TAG, "Loaded ${sortedAlerts.size} alerts")

                renderNotifications(sortedAlerts)
            }

            override fun onCancelled(error: DatabaseError) {
                Log.e(TAG, "onCancelled: ${error.message}")
                if (_binding == null) return
                showEmptyState("Failed to load notifications")
            }
        }

        alertsRef.addValueEventListener(valueEventListener)

        binding.clearAlertButton.setOnClickListener {
            alertsRef.removeValue()
                .addOnSuccessListener {
                    if (isAdded) {
                        Toast.makeText(
                            requireContext(),
                            "Alert history cleared",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
                .addOnFailureListener {
                    if (isAdded) {
                        Toast.makeText(
                            requireContext(),
                            "Failed to clear alerts",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
        }
    }

    private fun renderNotifications(alerts: List<AlertItem>) {
        if (_binding == null) return

        binding.notificationsContainer.removeAllViews()
        binding.emptyState.visibility = View.GONE
        binding.notificationsContainer.visibility = View.VISIBLE

        for (alert in alerts) {
            val card = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundColor(Color.parseColor("#D14D72"))
                setPadding(28, 28, 28, 28)

                val params = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
                params.bottomMargin = 24
                layoutParams = params
            }

            val label = TextView(requireContext()).apply {
                text = "ALERT #${alert.eventNumber}"
                setTextColor(Color.WHITE)
                textSize = 13f
                setTypeface(null, android.graphics.Typeface.BOLD)
            }

            val title = TextView(requireContext()).apply {
                text = alert.title
                setTextColor(Color.WHITE)
                textSize = 18f
                setTypeface(null, android.graphics.Typeface.BOLD)
                setPadding(0, 12, 0, 0)
            }

            val message = TextView(requireContext()).apply {
                text = "${alert.message}\nPeak-to-peak: ${alert.peakToPeak}\nSound level: ${alert.soundLevel}"
                setTextColor(Color.WHITE)
                textSize = 14f
                setPadding(0, 12, 0, 0)
            }

            val time = TextView(requireContext()).apply {
                text = "Timestamp: ${alert.timestamp}"
                setTextColor(Color.parseColor("#FFE6EE"))
                textSize = 13f
                setPadding(0, 16, 0, 0)
            }

            card.addView(label)
            card.addView(title)
            card.addView(message)
            card.addView(time)

            binding.notificationsContainer.addView(card)
        }
    }

    private fun showEmptyState(message: String) {
        if (_binding == null) return
        binding.notificationsContainer.removeAllViews()
        binding.notificationsContainer.visibility = View.GONE
        binding.emptyState.visibility = View.VISIBLE
        binding.emptyState.text = message
    }

    override fun onDestroyView() {
        super.onDestroyView()
        if (::valueEventListener.isInitialized && ::alertsRef.isInitialized) {
            alertsRef.removeEventListener(valueEventListener)
        }
        _binding = null
    }
}
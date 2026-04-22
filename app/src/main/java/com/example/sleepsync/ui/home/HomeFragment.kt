package com.example.sleepsync.ui.home

import android.os.Bundle
import android.view.View
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.sleepsync.DeviceActionManager
import com.example.sleepsync.R
import com.example.sleepsync.UserPrefs
import com.example.sleepsync.databinding.FragmentHomeBinding
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.launch

class HomeFragment : Fragment(R.layout.fragment_home) {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private val cameraUrl = "http://172.20.10.6" // Roa'a's Link
    private val databaseUrl = "https://sleepsync-auth-default-rtdb.firebaseio.com/"

    private var cryingListener: ValueEventListener? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        _binding = FragmentHomeBinding.bind(view)

        val name = UserPrefs.getName(requireContext())
        binding.homeTitle.text = "$name’s Live View 👶"
        binding.homeSubtitle.text = "View $name in real-time."

        val webView: WebView = binding.cameraWebView
        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true
        webView.settings.loadsImagesAutomatically = true
        webView.webViewClient = WebViewClient()

        viewLifecycleOwner.lifecycleScope.launch {
            DeviceActionManager.uiState.collect { state ->
                if (_binding == null) return@collect

                binding.rockerChip.text =
                    if (state.rockerOn) "Rocker On" else "Rocker Off"

                binding.musicChip.text =
                    if (state.musicOn) "Music Vol ${state.musicVolume}" else "Music Off"

                binding.lightChip.text =
                    if (state.ledOn) "Light ${state.ledBrightness}%" else "Light Off"
            }
        }

        val cryingRef = FirebaseDatabase
            .getInstance(databaseUrl)
            .getReference("devices")
            .child("crib1")
            .child("babyDetectionEnabled")

        cryingListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (_binding == null) return

                val enabled = snapshot.getValue(Boolean::class.java) ?: true
                binding.statusChip.text =
                    if (enabled) "Cry Detection On" else "Cry Detection Off"
            }

            override fun onCancelled(error: DatabaseError) {}
        }

        cryingRef.addValueEventListener(cryingListener!!)

        loadFreshCameraPage()
    }

    override fun onResume() {
        super.onResume()
        loadFreshCameraPage()
    }

    override fun onPause() {
        super.onPause()

        _binding?.cameraWebView?.apply {
            stopLoading()
            loadUrl("about:blank")
            onPause()
        }
    }

    override fun onDestroyView() {
        cryingListener?.let {
            FirebaseDatabase
                .getInstance(databaseUrl)
                .getReference("devices")
                .child("crib1")
                .child("babyDetectionEnabled")
                .removeEventListener(it)
        }
        cryingListener = null

        _binding?.cameraWebView?.apply {
            stopLoading()
            loadUrl("about:blank")
            clearHistory()
            removeAllViews()
            destroy()
        }

        _binding = null
        super.onDestroyView()
    }

    private fun loadFreshCameraPage() {
        _binding?.cameraWebView?.apply {
            stopLoading()
            loadUrl("about:blank")
            clearCache(true)
            clearHistory()
            onResume()
            loadUrl(cameraUrl)
        }
    }
}
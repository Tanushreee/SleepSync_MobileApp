package com.example.sleepsync.ui.home

import android.os.Bundle
import android.view.View
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.fragment.app.Fragment
import com.example.sleepsync.R
import com.example.sleepsync.UserPrefs
import com.example.sleepsync.databinding.FragmentHomeBinding

class HomeFragment : Fragment(R.layout.fragment_home) {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private val cameraUrl = "http://172.20.10.6" // Roa'a's Link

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
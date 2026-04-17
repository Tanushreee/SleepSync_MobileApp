package com.example.sleepsync.ui.home

import android.os.Bundle
import android.view.View
import android.webkit.WebView
import androidx.fragment.app.Fragment
import com.example.sleepsync.R
import com.example.sleepsync.UserPrefs
import com.example.sleepsync.databinding.FragmentHomeBinding

class HomeFragment : Fragment(R.layout.fragment_home) {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        _binding = FragmentHomeBinding.bind(view)

        val name = UserPrefs.getName(requireContext())
        binding.homeTitle.text = "$name’s Live View 👶"
        binding.homeSubtitle.text = "View $name in real-time."

        val webView: WebView = binding.cameraWebView
        webView.settings.javaScriptEnabled = true
        webView.loadUrl("http://172.20.10.6")
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
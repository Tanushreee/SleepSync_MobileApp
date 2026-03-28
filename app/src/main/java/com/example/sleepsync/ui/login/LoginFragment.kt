package com.example.sleepsync.ui.login

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.example.sleepsync.R
import com.example.sleepsync.databinding.FragmentLoginBinding

class LoginFragment : Fragment(R.layout.fragment_login) {

    private var _binding: FragmentLoginBinding? = null
    private val binding get() = _binding!!

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        _binding = FragmentLoginBinding.bind(view)

        val emailEditText: EditText = binding.emailEditText
        val passwordEditText: EditText = binding.passwordEditText
        val signInButton: Button = binding.signInButton
        val googleButton: Button = binding.googleButton
        val rememberMeCheckBox: CheckBox = binding.rememberMeCheckBox
        val createAccountText: TextView = binding.createAccountText

        signInButton.setOnClickListener {
            val email = emailEditText.text.toString().trim()
            val password = passwordEditText.text.toString().trim()

            if (email.isEmpty()) {
                emailEditText.error = "Enter your email"
                return@setOnClickListener
            }

            if (password.isEmpty()) {
                passwordEditText.error = "Enter your password"
                return@setOnClickListener
            }

            findNavController().navigate(R.id.navigation_home)
        }

        googleButton.setOnClickListener {
            Toast.makeText(
                requireContext(),
                "Google sign in clicked",
                Toast.LENGTH_SHORT
            ).show()
        }

        createAccountText.setOnClickListener {
            Toast.makeText(
                requireContext(),
                "Create account clicked",
                Toast.LENGTH_SHORT
            ).show()
        }

        rememberMeCheckBox.setOnCheckedChangeListener { _, isChecked ->
            Toast.makeText(
                requireContext(),
                if (isChecked) "Remember me enabled" else "Remember me disabled",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
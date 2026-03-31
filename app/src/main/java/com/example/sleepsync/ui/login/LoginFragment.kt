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
import com.google.firebase.auth.FirebaseAuth

class LoginFragment : Fragment(R.layout.fragment_login) {

    private var _binding: FragmentLoginBinding? = null
    private val binding get() = _binding!!

    private lateinit var auth: FirebaseAuth

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        _binding = FragmentLoginBinding.bind(view)
        auth = FirebaseAuth.getInstance()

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

            auth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        Toast.makeText(
                            requireContext(),
                            "Login successful",
                            Toast.LENGTH_SHORT
                        ).show()

                        findNavController().navigate(R.id.navigation_home)
                    } else {
                        Toast.makeText(
                            requireContext(),
                            task.exception?.message ?: "Login failed",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
        }

        googleButton.setOnClickListener {
            Toast.makeText(
                requireContext(),
                "Google sign in not wired yet",
                Toast.LENGTH_SHORT
            ).show()
        }

        createAccountText.setOnClickListener {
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

            auth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        Toast.makeText(
                            requireContext(),
                            "Account created",
                            Toast.LENGTH_SHORT
                        ).show()

                        findNavController().navigate(R.id.navigation_home)
                    } else {
                        Toast.makeText(
                            requireContext(),
                            task.exception?.message ?: "Sign up failed",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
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
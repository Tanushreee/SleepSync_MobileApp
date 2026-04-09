package com.example.sleepsync.ui.login

import android.content.Context
import android.os.Bundle
import android.util.Log
import android.util.Patterns
import android.view.View
import android.widget.Toast
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.example.sleepsync.R
import com.example.sleepsync.databinding.FragmentLoginBinding
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class LoginFragment : Fragment(R.layout.fragment_login) {

    private var _binding: FragmentLoginBinding? = null
    private val binding get() = _binding!!

    private lateinit var auth: FirebaseAuth
    private lateinit var credentialManager: CredentialManager

    companion object {
        private const val TAG = "LoginFragment"
        private const val PREFS_NAME = "SleepSyncPrefs"
        private const val KEY_REMEMBER_ME = "remember_me"
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        _binding = FragmentLoginBinding.bind(view)
        auth = FirebaseAuth.getInstance()
        credentialManager = CredentialManager.create(requireContext())

        loadRememberMeState()

        if (auth.currentUser != null) {
            navigateToHome()
            return
        }

        binding.signInButton.setOnClickListener {
            signInWithEmail()
        }

        binding.googleButton.setOnClickListener {
            launchGoogleSignIn()
        }

        binding.createAccountText.setOnClickListener {
            createAccountWithEmail()
        }

        binding.rememberMeCheckBox.setOnCheckedChangeListener { _, isChecked ->
            saveRememberMeState(isChecked)
        }
    }

    private fun signInWithEmail() {
        val email = binding.emailEditText.text.toString().trim()
        val password = binding.passwordEditText.text.toString().trim()

        if (!validateInputs(email, password, requirePasswordLength = false)) return

        setLoading(true)

        auth.signInWithEmailAndPassword(email, password)
            .addOnCompleteListener { task ->
                setLoading(false)

                if (task.isSuccessful) {
                    Toast.makeText(requireContext(), "Login successful", Toast.LENGTH_SHORT).show()
                    navigateToHome()
                } else {
                    Log.e(TAG, "Email login failed", task.exception)
                    Toast.makeText(
                        requireContext(),
                        task.exception?.localizedMessage ?: "Login failed",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
    }

    private fun createAccountWithEmail() {
        val email = binding.emailEditText.text.toString().trim()
        val password = binding.passwordEditText.text.toString().trim()

        if (!validateInputs(email, password, requirePasswordLength = true)) return

        setLoading(true)

        auth.createUserWithEmailAndPassword(email, password)
            .addOnCompleteListener { task ->
                setLoading(false)

                if (task.isSuccessful) {
                    Toast.makeText(
                        requireContext(),
                        "Account created successfully",
                        Toast.LENGTH_SHORT
                    ).show()

                    // Optional: clear fields
                    binding.emailEditText.text?.clear()
                    binding.passwordEditText.text?.clear()

                    navigateToHome()
                } else {
                    Log.e(TAG, "Create account failed", task.exception)
                    Toast.makeText(
                        requireContext(),
                        task.exception?.localizedMessage ?: "Could not create account",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
    }

    private fun validateInputs(
        email: String,
        password: String,
        requirePasswordLength: Boolean
    ): Boolean {
        binding.emailEditText.error = null
        binding.passwordEditText.error = null

        if (email.isEmpty()) {
            binding.emailEditText.error = "Enter your email"
            binding.emailEditText.requestFocus()
            return false
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.emailEditText.error = "Enter a valid email"
            binding.emailEditText.requestFocus()
            return false
        }

        if (password.isEmpty()) {
            binding.passwordEditText.error = "Enter your password"
            binding.passwordEditText.requestFocus()
            return false
        }

        if (requirePasswordLength && password.length < 6) {
            binding.passwordEditText.error = "Password must be at least 6 characters"
            binding.passwordEditText.requestFocus()
            return false
        }

        return true
    }

    private fun launchGoogleSignIn() {
        val serverClientId = try {
            getString(R.string.default_web_client_id)
        } catch (e: Exception) {
            Toast.makeText(
                requireContext(),
                "Missing default_web_client_id",
                Toast.LENGTH_LONG
            ).show()
            Log.e(TAG, "default_web_client_id missing", e)
            return
        }

        val googleIdOption = GetGoogleIdOption.Builder()
            .setServerClientId(serverClientId)
            .setFilterByAuthorizedAccounts(false)
            .setAutoSelectEnabled(false)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                setLoading(true)

                val result = credentialManager.getCredential(
                    context = requireContext(),
                    request = request
                )

                val credential = result.credential

                if (
                    credential is CustomCredential &&
                    credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                ) {
                    val googleIdTokenCredential =
                        GoogleIdTokenCredential.createFrom(credential.data)

                    firebaseAuthWithGoogle(googleIdTokenCredential.idToken)
                } else {
                    setLoading(false)
                    Toast.makeText(
                        requireContext(),
                        "Unexpected credential type",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            } catch (e: Exception) {
                setLoading(false)
                Log.e(TAG, "Google sign-in crashed", e)
                Toast.makeText(
                    requireContext(),
                    "Google sign-in failed: ${e.localizedMessage}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private suspend fun firebaseAuthWithGoogle(idToken: String) {
        val firebaseCredential = GoogleAuthProvider.getCredential(idToken, null)

        try {
            auth.signInWithCredential(firebaseCredential).await()
            setLoading(false)

            Toast.makeText(
                requireContext(),
                "Google sign-in successful",
                Toast.LENGTH_SHORT
            ).show()

            navigateToHome()
        } catch (e: Exception) {
            setLoading(false)
            Log.e(TAG, "Firebase Google auth failed", e)
            Toast.makeText(
                requireContext(),
                "Firebase auth failed: ${e.localizedMessage}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun setLoading(isLoading: Boolean) {
        binding.signInButton.isEnabled = !isLoading
        binding.googleButton.isEnabled = !isLoading
        binding.createAccountText.isEnabled = !isLoading
        binding.rememberMeCheckBox.isEnabled = !isLoading

        binding.signInButton.text = if (isLoading) "Please wait..." else "Sign in"
    }

    private fun navigateToHome() {
        findNavController().navigate(R.id.navigation_home)
    }

    private fun saveRememberMeState(enabled: Boolean) {
        val prefs = requireContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_REMEMBER_ME, enabled).apply()
    }

    private fun loadRememberMeState() {
        val prefs = requireContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val rememberMe = prefs.getBoolean(KEY_REMEMBER_ME, false)
        binding.rememberMeCheckBox.isChecked = rememberMe
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
package com.example.authexam

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialException
import androidx.lifecycle.lifecycleScope
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.launch
import java.util.UUID

class MainActivity : AppCompatActivity() {
    private lateinit var store: TokenStore
    private lateinit var tvStatus: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        store = TokenStore(this)
        val etEmail = findViewById<EditText>(R.id.etEmail)
        val etPassword = findViewById<EditText>(R.id.etPassword)
        tvStatus = findViewById(R.id.tvStatus)

        findViewById<Button>(R.id.btnRegister).setOnClickListener {
            val email = etEmail.text.toString().trim()
            val pass = etPassword.text.toString()
            if (email.isEmpty() || pass.length < 4) {
                tvStatus.text = "Введите почту и пароль от 4 символов"
                return@setOnClickListener
            }
            if (!store.register(email, pass)) {
                tvStatus.text = "Пользователь уже существует"
                return@setOnClickListener
            }
            store.saveSession(email, "Локальный", "tok_${UUID.randomUUID()}")
            openProfile()
        }

        findViewById<Button>(R.id.btnLogin).setOnClickListener {
            val email = etEmail.text.toString().trim()
            val pass = etPassword.text.toString()
            if (!store.verify(email, pass)) {
                tvStatus.text = "Неверная почта или пароль"
                return@setOnClickListener
            }
            store.saveSession(email, "Локальный", "tok_${UUID.randomUUID()}")
            openProfile()
        }

        findViewById<Button>(R.id.btnGoogle).setOnClickListener {
            signInWithGoogle()
        }

        findViewById<Button>(R.id.btnBiometric).setOnClickListener {
            signInWithBiometrics()
        }
    }

    private fun signInWithGoogle() {
        val cm = CredentialManager.create(this)
        val option = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(getString(R.string.google_web_client_id))
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(option)
            .build()
        lifecycleScope.launch {
            try {
                val res = cm.getCredential(this@MainActivity, request)
                val cred = res.credential
                if (cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val google = GoogleIdTokenCredential.createFrom(cred.data)
                    store.saveSession(google.id, "Google", google.idToken)
                    openProfile()
                } else {
                    tvStatus.text = "Неизвестный тип учётных данных"
                }
            } catch (e: GetCredentialException) {
                tvStatus.text = "Ошибка Google: ${e.message}"
            }
        }
    }

    private fun signInWithBiometrics() {
        if (store.getToken() == null || !store.biometricEnabled) {
            tvStatus.text = "Нет сохранённой сессии для биометрии"
            return
        }
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        val can = BiometricManager.from(this).canAuthenticate(authenticators)
        if (can != BiometricManager.BIOMETRIC_SUCCESS) {
            tvStatus.text = "Биометрия недоступна"
            return
        }
        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    openProfile()
                }

                override fun onAuthenticationError(code: Int, errString: CharSequence) {
                    tvStatus.text = errString
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Вход в профиль")
            .setAllowedAuthenticators(authenticators)
            .build()
        prompt.authenticate(info)
    }

    private fun openProfile() {
        startActivity(Intent(this, ProfileActivity::class.java))
    }
}

package com.example.authexam

import android.os.Bundle
import android.widget.Button
import android.widget.CheckBox
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class ProfileActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_profile)

        val store = TokenStore(this)
        val token = store.getToken()
        if (token == null) {
            finish()
            return
        }

        val masked = if (token.length > 8) "${token.take(4)}...${token.takeLast(4)}" else token
        findViewById<TextView>(R.id.tvProfile).text =
            "Почта: ${store.getEmail()}\nСпособ: ${store.getProvider()}\nТокен: $masked"

        val cb = findViewById<CheckBox>(R.id.cbBiometric)
        cb.isChecked = store.biometricEnabled
        cb.setOnCheckedChangeListener { _, checked ->
            store.biometricEnabled = checked
        }

        findViewById<Button>(R.id.btnLogout).setOnClickListener {
            store.clearSession()
            finish()
        }
    }
}

package com.example.sicita.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.auth0.android.jwt.JWT

// ▼▼▼ IMPORT ADDED HERE ▼▼▼
import com.example.sicita.ui.ResetPasswordActivity
// ▲▲▲ END OF CHANGE ▲▲▲


class LauncherActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (handleDeepLink(intent)) {
            // If the deep link is handled, we finish this activity
            // so it doesn't proceed to check the session.
            return
        }

        checkUserSession()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (handleDeepLink(intent)) {
            // If a new deep link is handled while the app is open,
            // we also finish the current activity instance.
            finish()
        }
    }

    /**
     * Checks if the intent is a deep link for password reset and handles it.
     * @return true if the intent was a deep link and was handled, false otherwise.
     */
    private fun handleDeepLink(intent: Intent?): Boolean {
        // Check for the deep link action and data
        if (intent?.action == Intent.ACTION_VIEW && intent.data != null) {
            val path = intent.data?.path
            // Check if the path matches our reset password pattern
            if (path != null && path.startsWith("/reset-password")) {
                // Get the token from the last part of the URL
                val token = intent.data?.lastPathSegment
                if (!token.isNullOrEmpty()) {
                    // Create an intent for ResetPasswordActivity
                    val resetIntent = Intent(this, ResetPasswordActivity::class.java).apply {
                        // Pass the token as a String extra
                        putExtra("RESET_TOKEN", token)
                    }
                    startActivity(resetIntent)
                    // Finish LauncherActivity so the user doesn't return to a blank screen
                    finish()
                    return true // Indicate that the link was handled
                }
            }
        }
        return false // Indicate that it was not a handled deep link
    }

    private fun checkUserSession() {
        val sharedPref = getSharedPreferences("auth_prefs", Context.MODE_PRIVATE)
        val token = sharedPref.getString("jwt_token", null)

        var isTokenValid = false
        if (token != null) {
            try {
                val jwt = JWT(token)
                // Check if the token is not expired (with a 10-second buffer)
                if (!jwt.isExpired(10)) {
                    isTokenValid = true
                }
            } catch (e: Exception) {
                // Token is malformed or invalid
                isTokenValid = false
            }
        }

        val destinationIntent: Intent
        if (isTokenValid) {
            // If token is valid, go to MainActivity
            destinationIntent = Intent(this, MainActivity::class.java)
        } else {
            // If token is invalid or doesn't exist...
            if (token != null) {
                // Clear the old invalid token
                sharedPref.edit().clear().apply()
            }
            // Go to LoginActivity
            destinationIntent = Intent(this, LoginActivity::class.java)
        }

        // Navigate to the determined activity and clear the back stack
        destinationIntent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(destinationIntent)
        finish()
    }
}
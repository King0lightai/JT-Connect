package com.connectcompanion.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.mutableStateOf
import com.connectcompanion.app.ui.ConnectNavigation
import com.connectcompanion.app.ui.theme.ConnectTheme

class MainActivity : ComponentActivity() {
    private val openSession = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        openSession.value = intent?.getStringExtra(EXTRA_SESSION)
        setContent {
            ConnectTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    ConnectNavigation(openSession.value, onSessionOpened = { openSession.value = null })
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(EXTRA_SESSION)?.let { openSession.value = it }
    }

    companion object {
        const val EXTRA_SESSION = "session"
    }
}

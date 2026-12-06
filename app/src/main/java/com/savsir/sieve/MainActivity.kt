package com.savsir.sieve

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.savsir.sieve.core.model.DecisionKind
import com.savsir.sieve.notify.DigestManager
import com.savsir.sieve.ui.nav.SieveNavHost
import com.savsir.sieve.ui.theme.SieveTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null && (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) == 0) {
            handleIntent(intent)
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                val app = application as SieveApp
                app.ensureChannels()
                app.container.listenerConnection.ensureConnected()
            }
        }
        setContent {
            SieveTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    SieveNavHost()
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val extra = intent?.getStringExtra(DigestManager.EXTRA_OPEN_HISTORY_FILTER) ?: return
        intent.removeExtra(DigestManager.EXTRA_OPEN_HISTORY_FILTER)
        val kind = DecisionKind.entries.firstOrNull { it.name == extra } ?: return
        (application as SieveApp).container.pendingHistoryFilter.value = kind
    }
}

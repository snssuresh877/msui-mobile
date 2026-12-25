package dev.msui.mobile

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.msui.mobile.ui.LauncherRoot
import dev.msui.mobile.ui.LauncherScreen
import dev.msui.mobile.ui.LauncherViewModel
import dev.msui.mobile.ui.theme.MsuiTheme

/**
 * SingleTask Home Launcher Activity.
 *
 * Battery discipline:
 * - Registers `ACTION_TIME_TICK` only between `onStart()` and `onStop()`.
 * - No permanent polling loops or foreground services.
 */
class MainActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()
    private var timeReceiverRegistered = false

    private val timeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            viewModel.refreshClock()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    // HOME launcher stays on Home rather than finishing.
                    viewModel.onBackPressed()
                }
            },
        )

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            MsuiTheme(config = state.persisted.config) {
                LauncherRoot(
                    state = state,
                    viewModel = viewModel,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN) {
            viewModel.navigateTo(LauncherScreen.HOME)
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.onStart()
        if (!timeReceiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_TIME_TICK)
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
            }
            ContextCompat.registerReceiver(
                this,
                timeReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            timeReceiverRegistered = true
        }
    }

    override fun onStop() {
        if (timeReceiverRegistered) {
            runCatching { unregisterReceiver(timeReceiver) }
            timeReceiverRegistered = false
        }
        viewModel.onStop()
        super.onStop()
    }
}

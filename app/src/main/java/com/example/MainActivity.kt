package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.notifications.OrderPushNotificationHelper
import com.example.ui.CryptyApp
import com.example.ui.theme.CryptyTheme
import com.example.ui.viewmodel.CryptyViewModel
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    private val pendingNotificationOrderId = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingNotificationOrderId.value = extractNotificationOrderId(intent)

        setContent {
            CryptyTheme {
                val vm: CryptyViewModel = viewModel()
                val deepLinkOrderId by pendingNotificationOrderId.collectAsStateWithLifecycle()
                CryptyApp(
                    viewModel = vm,
                    pendingNotificationOrderId = deepLinkOrderId,
                    onConsumeNotificationOrderId = { pendingNotificationOrderId.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractNotificationOrderId(intent)?.let { orderId ->
            pendingNotificationOrderId.value = orderId
        }
    }

    private fun extractNotificationOrderId(intent: Intent?): String? {
        if (intent == null) return null
        return (intent.getStringExtra(OrderPushNotificationHelper.EXTRA_ORDER_ID)
            ?: intent.getStringExtra("order_id"))
            ?.takeIf { it.isNotBlank() }
    }
}


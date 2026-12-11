package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import com.example.ui.VezoraViewModel
import com.example.ui.navigation.VezoraApp
import com.example.util.configureAppCheck

class MainActivity : FragmentActivity() {

    private val viewModel: VezoraViewModel by viewModels()
    private var quickAddTrigger by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // MUST execute before setContent or ViewModel usage so Firebase App Check
        // persists any debug secret and registers the provider factory first.
        configureAppCheck(this, intent)

        if (intent?.getBooleanExtra("quick_add_expense", false) == true) {
            quickAddTrigger += 1
        }

        enableEdgeToEdge()
        setContent {
            VezoraApp(
                viewModel = viewModel,
                quickAddIntentTrigger = quickAddTrigger
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra("quick_add_expense", false)) {
            quickAddTrigger += 1
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.onAppForegrounded()
    }

    override fun onStop() {
        super.onStop()
        viewModel.onAppBackgrounded()
    }
}

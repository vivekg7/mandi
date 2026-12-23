package com.crylo.mandi

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.ui.platform.LocalContext
import com.crylo.mandi.data.AppLanguage
import com.crylo.mandi.ui.DetailLink
import com.crylo.mandi.ui.MandiApp
import com.crylo.mandi.ui.MandiViewModel

class MainActivity : ComponentActivity() {
    private val vm: MandiViewModel by viewModels()

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguage.localize(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        AppLanguage.migrate(this)
        // Only on a fresh start: a recreated activity (rotation, a language switch) still
        // carries the notification's intent, and the view model already shows its screen.
        if (savedInstanceState == null) DetailLink.open(vm, intent)
        setContent {
            val context = LocalContext.current
            // minSdk 31, so Material You colours are always available.
            val scheme = if (isSystemInDarkTheme()) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            MaterialTheme(colorScheme = scheme) {
                BackHandler(enabled = vm.backStack.size > 1) { vm.back() }
                MandiApp(vm)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        vm.onStart()
    }

    /** A link (a tapped notification, say) while the app is already running: show its price over the current screen. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        DetailLink.open(vm, intent)
    }
}

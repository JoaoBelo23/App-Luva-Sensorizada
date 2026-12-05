package com.librasconnect

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.librasconnect.presentation.home.LibrasConnectRoute
import com.librasconnect.presentation.home.LibrasConnectViewModel
import com.librasconnect.presentation.theme.LibrasConnectTheme

class MainActivity : ComponentActivity() {

    private val viewModel: LibrasConnectViewModel by viewModels {
        val app = application as LibrasConnectApp
        LibrasConnectViewModel.factory(app.container)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                scrim = android.graphics.Color.TRANSPARENT,
                darkScrim = android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                scrim = android.graphics.Color.TRANSPARENT,
                darkScrim = android.graphics.Color.TRANSPARENT
            )
        )
        setContent {
            LibrasConnectTheme {
                LibrasConnectRoute(viewModel = viewModel)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.onAppForegroundChanged(true)
    }

    override fun onStop() {
        super.onStop()
        viewModel.onStopScan()
        viewModel.onAppForegroundChanged(false)
    }

    override fun onDestroy() {
        if (isFinishing && !isChangingConfigurations) {
            viewModel.onAppForegroundChanged(false)
        }
        super.onDestroy()
    }
}

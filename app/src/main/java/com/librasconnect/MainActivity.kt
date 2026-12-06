package com.librasconnect

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.librasconnect.presentation.alphabet.LibrasAlphabetViewModel
import com.librasconnect.presentation.catalog.LibrasCatalogViewModel
import com.librasconnect.presentation.home.LibrasConnectViewModel
import com.librasconnect.presentation.home.VoiceToLibrasViewModel
import com.librasconnect.presentation.navigation.LibrasAppShell
import com.librasconnect.presentation.theme.LibrasConnectTheme

class MainActivity : ComponentActivity() {

    private val viewModel: LibrasConnectViewModel by viewModels {
        val app = application as LibrasConnectApp
        LibrasConnectViewModel.factory(app.container)
    }

    private val voiceViewModel: VoiceToLibrasViewModel by viewModels {
        val app = application as LibrasConnectApp
        VoiceToLibrasViewModel.factory(app.container)
    }

    private val catalogViewModel: LibrasCatalogViewModel by viewModels {
        val app = application as LibrasConnectApp
        LibrasCatalogViewModel.factory(app.container)
    }

    private val alphabetViewModel: LibrasAlphabetViewModel by viewModels {
        val app = application as LibrasConnectApp
        LibrasAlphabetViewModel.factory(app.container)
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
                LibrasAppShell(
                    homeViewModel = viewModel,
                    voiceViewModel = voiceViewModel,
                    catalogViewModel = catalogViewModel,
                    alphabetViewModel = alphabetViewModel
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.onAppForegroundChanged(true)
        voiceViewModel.onAppResumed()
    }

    override fun onStop() {
        super.onStop()
        viewModel.onStopScan()
        viewModel.onAppForegroundChanged(false)
        voiceViewModel.onScreenStopped()
        catalogViewModel.onTabVisibilityChanged(false)
        alphabetViewModel.onTabVisibilityChanged(false)
    }

    override fun onDestroy() {
        if (isFinishing && !isChangingConfigurations) {
            viewModel.onAppForegroundChanged(false)
            voiceViewModel.onScreenStopped()
            catalogViewModel.onTabVisibilityChanged(false)
            alphabetViewModel.onTabVisibilityChanged(false)
        }
        super.onDestroy()
    }
}

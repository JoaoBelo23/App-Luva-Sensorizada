package com.librasconnect.presentation.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.SignLanguage
import androidx.compose.material.icons.outlined.SortByAlpha
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.librasconnect.presentation.alphabet.LibrasAlphabetRoute
import com.librasconnect.presentation.alphabet.LibrasAlphabetViewModel
import com.librasconnect.presentation.catalog.LibrasCatalogRoute
import com.librasconnect.presentation.catalog.LibrasCatalogViewModel
import com.librasconnect.presentation.home.LibrasConnectRoute
import com.librasconnect.presentation.home.LibrasConnectViewModel
import com.librasconnect.presentation.home.LibrasTestTags
import com.librasconnect.presentation.home.VoiceToLibrasViewModel
import com.librasconnect.presentation.theme.LibrasColors

@Composable
fun LibrasAppShell(
    homeViewModel: LibrasConnectViewModel,
    voiceViewModel: VoiceToLibrasViewModel,
    catalogViewModel: LibrasCatalogViewModel,
    alphabetViewModel: LibrasAlphabetViewModel,
    modifier: Modifier = Modifier
) {
    var currentSection by rememberSaveable { mutableStateOf(AppSection.COMMUNICATION) }
    val homeUiState by homeViewModel.uiState.collectAsStateWithLifecycle()

    BackHandler(enabled = currentSection != AppSection.COMMUNICATION) {
        currentSection = AppSection.COMMUNICATION
    }

    LaunchedEffect(currentSection) {
        if (currentSection != AppSection.COMMUNICATION) {
            voiceViewModel.onScreenStopped()
        }
        catalogViewModel.onTabVisibilityChanged(currentSection == AppSection.CATALOG)
        alphabetViewModel.onTabVisibilityChanged(currentSection == AppSection.ALPHABET)
    }

    val showBottomBar = !(currentSection == AppSection.COMMUNICATION && homeUiState.isFullscreen)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = LibrasColors.ScreenBackground,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = LibrasColors.SoftSurface,
                    modifier = Modifier.testTag(LibrasTestTags.BOTTOM_NAV_BAR)
                ) {
                    val itemColors = NavigationBarItemDefaults.colors(
                        selectedIconColor = LibrasColors.AudioButtonContent,
                        selectedTextColor = LibrasColors.PrimaryInk,
                        indicatorColor = LibrasColors.AudioButtonContainer,
                        unselectedIconColor = LibrasColors.SecondaryInk,
                        unselectedTextColor = LibrasColors.SecondaryInk
                    )

                    NavigationBarItem(
                        selected = currentSection == AppSection.COMMUNICATION,
                        onClick = { currentSection = AppSection.COMMUNICATION },
                        icon = {
                            Icon(
                                imageVector = Icons.Outlined.SignLanguage,
                                contentDescription = AppSection.COMMUNICATION.label
                            )
                        },
                        label = { Text(AppSection.COMMUNICATION.label) },
                        colors = itemColors,
                        modifier = Modifier.testTag(LibrasTestTags.NAV_COMMUNICATION)
                    )

                    NavigationBarItem(
                        selected = currentSection == AppSection.CATALOG,
                        onClick = { currentSection = AppSection.CATALOG },
                        icon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.MenuBook,
                                contentDescription = AppSection.CATALOG.label
                            )
                        },
                        label = { Text(AppSection.CATALOG.label) },
                        colors = itemColors,
                        modifier = Modifier.testTag(LibrasTestTags.NAV_CATALOG)
                    )

                    NavigationBarItem(
                        selected = currentSection == AppSection.ALPHABET,
                        onClick = { currentSection = AppSection.ALPHABET },
                        icon = {
                            Icon(
                                imageVector = Icons.Outlined.SortByAlpha,
                                contentDescription = AppSection.ALPHABET.label
                            )
                        },
                        label = { Text(AppSection.ALPHABET.label) },
                        colors = itemColors,
                        modifier = Modifier.testTag(LibrasTestTags.NAV_ALPHABET)
                    )
                }
            }
        }
    ) { innerPadding ->
        val contentModifier = Modifier
            .fillMaxSize()
            .padding(bottom = innerPadding.calculateBottomPadding())

        when (currentSection) {
            AppSection.COMMUNICATION -> {
                LibrasConnectRoute(
                    viewModel = homeViewModel,
                    voiceViewModel = voiceViewModel,
                    applyNavigationBarsPadding = false,
                    modifier = contentModifier
                )
            }

            AppSection.CATALOG -> {
                LibrasCatalogRoute(
                    viewModel = catalogViewModel,
                    modifier = contentModifier
                )
            }

            AppSection.ALPHABET -> {
                LibrasAlphabetRoute(
                    viewModel = alphabetViewModel,
                    modifier = contentModifier
                )
            }
        }
    }
}

package com.mert.paticat.ui.screens.main

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.rememberNavController
import com.mert.paticat.MainViewModel
import com.mert.paticat.R
import com.mert.paticat.ui.designsystem.ButtonSize
import com.mert.paticat.ui.designsystem.KittieButton
import com.mert.paticat.ui.designsystem.StickerSurface
import com.mert.paticat.ui.navigation.PatiCatNavHost
import com.mert.paticat.ui.theme.Kittie
import com.mert.paticat.ui.theme.Motion
import com.mert.paticat.ui.theme.contentOn

@Composable
fun MainScreen(
    viewModel: MainViewModel = hiltViewModel(),
    updateDownloaded: Boolean = false,
    onInstallUpdate: () -> Unit = {},
    onDismissUpdate: () -> Unit = {},
    onOnboardingCompleted: () -> Unit = {}
) {
    val navController = rememberNavController()
    val start by viewModel.startDestination.collectAsStateWithLifecycle()
    val pendingDeepLink by viewModel.pendingDeepLink.collectAsStateWithLifecycle()

    Box(Modifier.fillMaxSize().background(Kittie.colors.paper)) {
        val initialDestination = remember(start != null) { start } ?: return@Box
        PatiCatNavHost(
            navController = navController,
            startDestination = initialDestination,
            isOnboardingCompleted = start == MainViewModel.START_MAIN,
            pendingDeepLink = pendingDeepLink,
            onConsumeDeepLink = viewModel::consumeDeepLink,
            onOnboardingCompleted = onOnboardingCompleted
        )

        // Sticker-styled In-App Update banner positioned safely above the floating tab bar
        AnimatedVisibility(
            visible = updateDownloaded,
            enter = slideInVertically(Motion.pop()) { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 96.dp)
        ) {
            val c = Kittie.colors
            StickerSurface(
                modifier = Modifier.fillMaxWidth(),
                color = c.mint,
                corner = 22.dp,
                elevation = 5.dp,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.update_downloaded),
                        style = MaterialTheme.typography.titleSmall,
                        color = contentOn(c.mint),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(10.dp))
                    KittieButton(
                        text = stringResource(R.string.update_install),
                        onClick = onInstallUpdate,
                        color = c.card,
                        size = ButtonSize.Small
                    )
                }
            }
        }
    }
}

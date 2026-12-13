package com.mert.paticat

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.mert.paticat.data.local.preferences.ThemeMode
import com.mert.paticat.data.local.preferences.UserPreferencesRepository
import com.mert.paticat.ui.designsystem.LocalCatCoat
import com.mert.paticat.ui.screens.main.MainScreen
import com.mert.paticat.ui.theme.LocalDistanceUnit
import com.mert.paticat.ui.theme.LocalReducedMotion
import com.mert.paticat.ui.theme.NoOpHapticFeedback
import com.mert.paticat.ui.theme.WalkkittieTheme
import com.mert.paticat.ui.theme.isReducedMotionEnabled
import com.mert.paticat.update.InAppUpdateManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    private val viewModel: MainViewModel by viewModels()

    @Inject
    lateinit var stepCounterManager: StepCounterManager

    @Inject
    lateinit var userPreferencesRepository: UserPreferencesRepository

    private lateinit var inAppUpdateManager: InAppUpdateManager

    private val updateResultLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == RESULT_CANCELED) {
            inAppUpdateManager.onDeclined()
        } else if (result.resultCode != RESULT_OK) {
            Log.w("InAppUpdate", "Update flow failed, resultCode: ${result.resultCode}")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        inAppUpdateManager = InAppUpdateManager(this, updateResultLauncher)
        handleDeepLinkIntent(intent)

        lifecycleScope.launch {
            // Sync Locale from DataStore
            val isLanguageSelected = userPreferencesRepository.isLanguageSelected.first()
            if (isLanguageSelected) {
                val savedLanguage = userPreferencesRepository.localeLanguage.first()
                val currentAppLocales = androidx.appcompat.app.AppCompatDelegate.getApplicationLocales()
                val currentLang = if (!currentAppLocales.isEmpty) currentAppLocales.get(0)?.language else null
                if (savedLanguage != currentLang) {
                    val appLocale = androidx.core.os.LocaleListCompat.forLanguageTags(savedLanguage)
                    androidx.appcompat.app.AppCompatDelegate.setApplicationLocales(appLocale)
                }
            }

            // Defer permissions and update prompts until after onboarding so
            // brand-new users meet their cat first with zero cold-launch popup bombardment.
            val onboarded = userPreferencesRepository.isOnboardingCompleted.first()
            if (onboarded) {
                stepCounterManager.initStepCounting()
                inAppUpdateManager.checkForUpdate()
            }
        }

        val reducedMotion = isReducedMotionEnabled()

        setContent {
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
            val catCoat by viewModel.catCoat.collectAsStateWithLifecycle()
            val hapticsEnabled by viewModel.hapticsEnabled.collectAsStateWithLifecycle()
            val distanceUnit by viewModel.distanceUnit.collectAsStateWithLifecycle()
            val updateReady by inAppUpdateManager.updateDownloaded.collectAsStateWithLifecycle()

            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val currentHaptic = LocalHapticFeedback.current

            WalkkittieTheme(darkTheme = darkTheme) {
                CompositionLocalProvider(
                    LocalCatCoat provides catCoat,
                    LocalDistanceUnit provides distanceUnit,
                    LocalReducedMotion provides reducedMotion,
                    LocalHapticFeedback provides if (hapticsEnabled) currentHaptic else NoOpHapticFeedback
                ) {
                    MainScreen(
                        viewModel = viewModel,
                        updateDownloaded = updateReady,
                        onInstallUpdate = { inAppUpdateManager.completeUpdate() },
                        onDismissUpdate = { inAppUpdateManager.dismissBanner() },
                        onOnboardingCompleted = { inAppUpdateManager.checkForUpdate() }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLinkIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        stepCounterManager.setAppVisible(true)
    }

    override fun onStop() {
        stepCounterManager.setAppVisible(false)
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        viewModel.onAppResumed()
        inAppUpdateManager.onResume()
        lifecycleScope.launch {
            userPreferencesRepository.recordAppOpened()
        }
    }

    override fun onDestroy() {
        inAppUpdateManager.onDestroy()
        super.onDestroy()
    }

    private fun handleDeepLinkIntent(intent: Intent?) {
        val target = intent?.getStringExtra(EXTRA_DEEP_LINK)
        if (!target.isNullOrBlank()) {
            viewModel.setDeepLink(target)
            intent.removeExtra(EXTRA_DEEP_LINK)
        }
    }

    companion object {
        const val EXTRA_DEEP_LINK = "extra_deep_link"
    }
}

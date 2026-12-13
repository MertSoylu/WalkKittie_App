package com.mert.paticat.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.mert.paticat.MainViewModel
import com.mert.paticat.ui.screens.activities.ActivitiesScreen
import com.mert.paticat.ui.screens.activities.Activity
import com.mert.paticat.ui.screens.activities.FireflyScreen
import com.mert.paticat.ui.screens.activities.FishingScreen
import com.mert.paticat.ui.screens.activities.PurrScreen
import com.mert.paticat.ui.screens.activities.TrailScreen
import com.mert.paticat.ui.screens.main.MainPagerScreen
import com.mert.paticat.ui.screens.onboarding.OnboardingScreen
import com.mert.paticat.ui.screens.settings.SettingsScreen
import com.mert.paticat.ui.screens.walk.ActiveWalkScreen
import com.mert.paticat.ui.theme.Motion

/**
 * Transitions:
 *  - onboarding -> main: the world "zooms in" (main scales down from 1.12 while fading in).
 *  - main -> settings: settings slides over on a spring while main recedes (scale 0.92 + dim).
 */
@Composable
fun PatiCatNavHost(
    navController: NavHostController,
    startDestination: String,
    isOnboardingCompleted: Boolean = startDestination == Screen.Main.route,
    pendingDeepLink: String? = null,
    onConsumeDeepLink: () -> Unit = {},
    onOnboardingCompleted: () -> Unit = {}
) {
    var requestedTab by rememberSaveable { mutableIntStateOf(-1) }

    LaunchedEffect(pendingDeepLink, isOnboardingCompleted) {
        if (pendingDeepLink == null || !isOnboardingCompleted) return@LaunchedEffect
        when (pendingDeepLink) {
            MainViewModel.DEEP_LINK_WALK -> {
                navController.navigate(Screen.Walk.route) { launchSingleTop = true }
            }
            MainViewModel.DEEP_LINK_CAT -> {
                navController.popBackStack(Screen.Main.route, inclusive = false)
                requestedTab = 1
            }
            MainViewModel.DEEP_LINK_HISTORY -> {
                navController.popBackStack(Screen.Main.route, inclusive = false)
                requestedTab = 2
            }
            MainViewModel.DEEP_LINK_TODAY -> {
                navController.popBackStack(Screen.Main.route, inclusive = false)
                requestedTab = 0
            }
        }
        onConsumeDeepLink()
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
        enterTransition = { fadeIn(Motion.fade(300)) },
        exitTransition = { fadeOut(Motion.fade(200)) },
    ) {
        composable(
            Screen.Onboarding.route,
            exitTransition = { scaleOut(tween(420, easing = Motion.EmphasizedAccelerate), targetScale = 0.9f) + fadeOut(tween(360)) },
        ) {
            OnboardingScreen(
                onFinished = {
                    onOnboardingCompleted()
                    navController.navigate(Screen.Main.route) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }

        composable(
            Screen.Main.route,
            enterTransition = { scaleIn(tween(700, easing = Motion.EmphasizedDecelerate), initialScale = 1.12f) + fadeIn(tween(450)) },
            exitTransition = { scaleOut(tween(420, easing = Motion.Emphasized), targetScale = 0.92f) + fadeOut(tween(420), targetAlpha = 0.35f) },
            popEnterTransition = { scaleIn(tween(460, easing = Motion.Emphasized), initialScale = 0.92f) + fadeIn(tween(300), initialAlpha = 0.35f) },
        ) {
            MainPagerScreen(
                onOpenSettings = { navController.navigate(Screen.Settings.route) },
                onOpenWalk = { navController.navigate(Screen.Walk.route) { launchSingleTop = true } },
                onOpenActivities = { navController.navigate(Screen.Activities.route) { launchSingleTop = true } },
                requestedTab = requestedTab,
                onConsumeRequestedTab = { requestedTab = -1 }
            )
        }

        composable(
            Screen.Settings.route,
            enterTransition = { slideInHorizontally(Motion.slide) { it } + fadeIn(tween(200)) },
            exitTransition = { fadeOut(tween(200)) },
            popExitTransition = { slideOutHorizontally(tween(380, easing = Motion.EmphasizedAccelerate)) { it } + fadeOut(tween(380)) },
        ) {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                onResetDone = {
                    navController.navigate(Screen.Onboarding.route) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }

        composable(
            Screen.Walk.route,
            enterTransition = { slideInVertically(Motion.slide) { it / 3 } + fadeIn(tween(260)) + scaleIn(tween(420, easing = Motion.EmphasizedDecelerate), initialScale = 0.96f) },
            popExitTransition = { slideOutVertically(tween(360, easing = Motion.EmphasizedAccelerate)) { it / 3 } + fadeOut(tween(300)) },
        ) { ActiveWalkScreen(onBack = { navController.popBackStack() }) }

        composable(
            Screen.Activities.route,
            enterTransition = { slideInHorizontally(Motion.slide) { it } + fadeIn(tween(200)) },
            exitTransition = { scaleOut(tween(380, easing = Motion.Emphasized), targetScale = 0.94f) + fadeOut(tween(380), targetAlpha = 0.4f) },
            popEnterTransition = { scaleIn(tween(420, easing = Motion.Emphasized), initialScale = 0.94f) + fadeIn(tween(300), initialAlpha = 0.4f) },
            popExitTransition = { slideOutHorizontally(tween(380, easing = Motion.EmphasizedAccelerate)) { it } + fadeOut(tween(380)) },
        ) {
            ActivitiesScreen(
                onBack = { navController.popBackStack() },
                onOpen = { a ->
                    navController.navigate(when (a) {
                        Activity.FISHING -> Screen.Fishing.route
                        Activity.TRAIL -> Screen.Trail.route
                        Activity.FIREFLY -> Screen.Firefly.route
                        Activity.PURR -> Screen.Purr.route
                    }) { launchSingleTop = true }
                },
                onOpenWalk = { navController.navigate(Screen.Walk.route) { launchSingleTop = true } }
            )
        }
        gameRoute(navController, Screen.Fishing.route) { back ->
            FishingScreen(
                onBack = back,
                onOpenWalk = { navController.navigate(Screen.Walk.route) { launchSingleTop = true } }
            )
        }
        gameRoute(navController, Screen.Trail.route) { back -> TrailScreen(onBack = back) }
        gameRoute(navController, Screen.Firefly.route) { back -> FireflyScreen(onBack = back) }
        gameRoute(navController, Screen.Purr.route) { back -> PurrScreen(onBack = back) }
    }
}

private fun androidx.navigation.NavGraphBuilder.gameRoute(
    navController: NavHostController,
    route: String,
    body: @Composable (back: () -> Unit) -> Unit,
) {
    composable(
        route,
        enterTransition = { scaleIn(tween(520, easing = Motion.EmphasizedDecelerate), initialScale = 0.82f) + fadeIn(tween(300)) },
        popExitTransition = { scaleOut(tween(340, easing = Motion.EmphasizedAccelerate), targetScale = 0.86f) + fadeOut(tween(300)) },
    ) { body { navController.popBackStack() } }
}

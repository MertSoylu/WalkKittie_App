package com.mert.paticat.widget

import android.content.Context
import android.util.Log
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import com.mert.paticat.data.local.preferences.UserPreferencesRepository
import com.mert.paticat.domain.model.Cat
import com.mert.paticat.domain.repository.CatRepository
import com.mert.paticat.domain.repository.HealthRepository
import com.mert.paticat.domain.repository.UserProfileRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Hilt access for the widget, which is not created by Hilt itself. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun catRepository(): CatRepository
    fun healthRepository(): HealthRepository
    fun userProfileRepository(): UserProfileRepository
    fun userPreferencesRepository(): UserPreferencesRepository
}

/**
 * Pushes the cat, today's steps and the step goal into every placed WalkKittie widget
 * ([CatWidget], [RingWidget], [SceneWidget]).
 */
object WidgetUpdater {
    private const val TAG = "WidgetUpdater"
    private const val DEFAULT_STEP_GOAL = 8000

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val widgets get() = listOf(CatWidget(), RingWidget(), SceneWidget())

    /** Publishes [cat] (with pending decay applied) to all widgets. */
    fun updateWidget(context: Context, cat: Cat) {
        val appContext = context.applicationContext ?: return
        scope.launch {
            try {
                pushState(appContext, cat)
            } catch (e: Exception) {
                Log.e(TAG, "Widget update failed", e)
            }
        }
    }

    /** Re-reads the cat from storage and publishes it to all widgets. Used after step syncs. */
    fun refreshFromStorage(context: Context) {
        val appContext = context.applicationContext ?: return
        scope.launch {
            try {
                val cat = EntryPointAccessors
                    .fromApplication(appContext, WidgetEntryPoint::class.java)
                    .catRepository()
                    .getCatOnce()
                pushState(appContext, cat)
            } catch (e: Exception) {
                Log.e(TAG, "Widget refresh failed", e)
            }
        }
    }

    /** Marks the Day-1 welcome widget task done whenever any widget is placed on the home screen. */
    fun markWidgetPlaced(context: Context) {
        val appContext = context.applicationContext ?: return
        scope.launch {
            runCatching {
                EntryPointAccessors
                    .fromApplication(appContext, WidgetEntryPoint::class.java)
                    .userPreferencesRepository()
                    .markWelcomeWidget()
            }
        }
    }

    private suspend fun pushState(context: Context, cat: Cat) {
        val entryPoint = EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java)
        val current = cat.decayedAt(System.currentTimeMillis())
        val steps = entryPoint.healthRepository().getTodayStats().first().steps
        val goal = entryPoint.userProfileRepository().getUserProfileOnce()?.dailyStepGoal ?: DEFAULT_STEP_GOAL

        val coat = entryPoint.userPreferencesRepository().catCoat.first()

        val manager = GlanceAppWidgetManager(context)
        for (widget in widgets) {
            for (glanceId in manager.getGlanceIds(widget.javaClass)) {
                updateAppWidgetState(context, glanceId) { prefs ->
                    prefs[WidgetKeys.CAT_NAME] = current.name
                    prefs[WidgetKeys.CAT_HUNGER] = current.hunger
                    prefs[WidgetKeys.CAT_MOOD] = current.mood
                    prefs[WidgetKeys.CAT_STATE] = current.state.name
                    prefs[WidgetKeys.TODAY_STEPS] = steps
                    prefs[WidgetKeys.STEP_GOAL] = goal
                    prefs[WidgetKeys.CAT_COAT] = coat
                    prefs[WidgetKeys.CAT_HAT] = current.equippedHatId.orEmpty()
                    prefs[WidgetKeys.CAT_SCENE] = current.equippedSceneId
                }
                widget.update(context, glanceId)
            }
        }
    }
}

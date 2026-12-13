package com.mert.paticat.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver

/** Shared receiver behaviour: every WalkKittie widget pulls fresh data when placed or updated. */
abstract class KittieWidgetReceiver : GlanceAppWidgetReceiver() {
    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetUpdater.refreshFromStorage(context)
        WidgetUpdater.markWidgetPlaced(context)
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        WidgetUpdater.refreshFromStorage(context)
    }
}

class CatWidgetReceiver : KittieWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CatWidget()
}

class RingWidgetReceiver : KittieWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = RingWidget()
}

class SceneWidgetReceiver : KittieWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SceneWidget()
}

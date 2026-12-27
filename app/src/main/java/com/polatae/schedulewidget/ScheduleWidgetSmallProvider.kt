package com.polatae.schedulewidget

import android.appwidget.AppWidgetManager
import android.content.Context

class ScheduleWidgetSmallProvider : ScheduleWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (appWidgetId in appWidgetIds) {
            updateWidgetWithLayout(context, appWidgetManager, appWidgetId, R.layout.widget_schedule_4x1, isCompact = true)
        }
    }
}

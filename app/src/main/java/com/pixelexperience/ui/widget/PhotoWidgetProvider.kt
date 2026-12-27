package com.pixelexperience.ui.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews
import com.pixelexperience.ui.R

/** Widget de foto sem texto ou controles: somente a imagem dentro da moldura Material You. */
class PhotoWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val views = RemoteViews(context.packageName, R.layout.widget_photo)
        appWidgetIds.forEach { appWidgetManager.updateAppWidget(it, views) }
    }
}
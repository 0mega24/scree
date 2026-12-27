package dev.omega24.scree

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.os.Bundle
import android.os.UserManager
import android.util.SizeF
import android.view.ViewGroup

/** The widgets this home screen hosts. The system ties them to [HOST_ID]: it must never change. */
class Widgets(private val context: Context) {
    val host = AppWidgetHost(context, HOST_ID)
    private val manager = AppWidgetManager.getInstance(context)
    private val views = HashMap<Int, AppWidgetHostView>()

    fun info(id: Int): AppWidgetProviderInfo? = manager.getAppWidgetInfo(id)

    fun bind(id: Int, provider: AppWidgetProviderInfo): Boolean =
        manager.bindAppWidgetIdIfAllowed(id, provider.profile, provider.provider, null)

    fun needsSetup(id: Int): Boolean {
        val info = info(id) ?: return false
        val optional = info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL != 0
        return info.configure != null && !optional
    }

    fun defaultHeight(id: Int): Int =
        ((info(id)?.minHeight ?: 0) / context.resources.displayMetrics.density).toInt().coerceIn(WIDGET_HEIGHTS)

    /** The view of widget [id], or null when its app is gone. */
    fun view(id: Int): AppWidgetHostView? {
        val info = info(id) ?: return null
        val view = views.getOrPut(id) { host.createView(context, id, info) }
        (view.parent as? ViewGroup)?.removeView(view)
        return view
    }

    fun resize(view: AppWidgetHostView, widthDp: Float, heightDp: Float) =
        view.updateAppWidgetSize(Bundle(), listOf(SizeF(widthDp, heightDp)))

    fun delete(id: Int) {
        views.remove(id)
        host.deleteAppWidgetId(id)
    }

    /** Frees ids that no layout uses, such as an add that was interrupted. */
    fun deleteExcept(used: Set<Int>) = host.appWidgetIds.filter { it !in used }.forEach(::delete)

    /** Every widget you can add, with the label of its app. */
    fun available(): List<Pair<String, AppWidgetProviderInfo>> {
        val packages = context.packageManager
        return context.getSystemService(UserManager::class.java).userProfiles
            .flatMap(manager::getInstalledProvidersForProfile)
            .map { info ->
                val app = info.activityInfo.applicationInfo.loadLabel(packages).toString()
                val name = info.loadLabel(packages)
                (if (name == app) app else "$app: $name") to info
            }
            .sortedBy { it.first.lowercase() }
    }

    private companion object {
        const val HOST_ID = 1
    }
}

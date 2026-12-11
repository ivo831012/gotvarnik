package bg.anastasov.gotvarnik.sys

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import bg.anastasov.gotvarnik.MainActivity
import bg.anastasov.gotvarnik.R
import bg.anastasov.gotvarnik.data.Shopping
import bg.anastasov.gotvarnik.data.Store

/** Уиджет на началния екран: списъкът за пазаруване с отметки. */
class ShopWidget : AppWidgetProvider() {

    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        ids.forEach { mgr.updateAppWidget(it, views(ctx, it)) }
        mgr.notifyAppWidgetViewDataChanged(ids, R.id.w_list)
    }

    override fun onReceive(ctx: Context, i: Intent) {
        if (i.action == TOGGLE) {
            val key = i.getStringExtra("key") ?: return
            val store = Store(ctx)
            synchronized(Store::class.java) {
                val d = store.load()
                val ch = if (key in d.shop.checked) d.shop.checked - key else d.shop.checked + key
                store.save(d.copy(shop = d.shop.copy(checked = ch)))
            }
            refresh(ctx)
            WidgetBus.changed?.invoke()
            return
        }
        super.onReceive(ctx, i)
    }

    companion object {
        const val TOGGLE = "bg.anastasov.gotvarnik.WIDGET_TOGGLE"

        fun refresh(ctx: Context) {
            val mgr = AppWidgetManager.getInstance(ctx)
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, ShopWidget::class.java))
            if (ids.isEmpty()) return
            ids.forEach { mgr.updateAppWidget(it, views(ctx, it)) }
            mgr.notifyAppWidgetViewDataChanged(ids, R.id.w_list)
        }

        private fun views(ctx: Context, id: Int): RemoteViews {
            val store = Store(ctx)
            val d = store.load()
            val items = Shopping.full(DocCache.withDrive(ctx, store.loadRecipes(), d.shop.selection.keys), d.shop)
            val left = items.count { it.key !in d.shop.checked }
            return RemoteViews(ctx.packageName, R.layout.widget_shop).apply {
                setTextViewText(R.id.w_count, if (items.isEmpty()) "" else "$left от ${items.size}")
                val svc = Intent(ctx, ShopWidgetService::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                svc.data = Uri.parse(svc.toUri(Intent.URI_INTENT_SCHEME))
                setRemoteAdapter(R.id.w_list, svc)
                setEmptyView(R.id.w_list, R.id.w_empty)
                setViewVisibility(R.id.w_empty, if (items.isEmpty()) View.VISIBLE else View.GONE)
                val tmpl = PendingIntent.getBroadcast(ctx, 0, Intent(ctx, ShopWidget::class.java).setAction(TOGGLE),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
                setPendingIntentTemplate(R.id.w_list, tmpl)
                val open = PendingIntent.getActivity(ctx, 1, Intent(ctx, MainActivity::class.java).setAction(MainActivity.OPEN_SHOP),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                setOnClickPendingIntent(R.id.w_head, open)
            }
        }
    }
}

object WidgetBus { @Volatile var changed: (() -> Unit)? = null }

class ShopWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory = Factory(applicationContext)

    private class Factory(val ctx: Context) : RemoteViewsFactory {
        private data class Row(val key: String, val name: String, val qty: String, val on: Boolean)
        private var rows = emptyList<Row>()

        override fun onCreate() {}
        override fun onDestroy() {}
        override fun onDataSetChanged() {
            val store = Store(ctx)
            val d = store.load()
            val all = Shopping.full(DocCache.withDrive(ctx, store.loadRecipes(), d.shop.selection.keys), d.shop)
            rows = all.map { Row(it.key, it.name, it.qty, it.key in d.shop.checked) }.sortedBy { it.on }
        }
        override fun getCount() = rows.size
        override fun getViewAt(pos: Int): RemoteViews {
            val r = rows.getOrNull(pos) ?: return RemoteViews(ctx.packageName, R.layout.widget_item)
            return RemoteViews(ctx.packageName, R.layout.widget_item).apply {
                setTextViewText(R.id.wi_name, r.name)
                setTextViewText(R.id.wi_qty, bg.anastasov.gotvarnik.data.Qty.main(r.qty).take(18))
                setImageViewResource(R.id.wi_box, if (r.on) R.drawable.widget_box_on else R.drawable.widget_box)
                setInt(R.id.wi_name, "setPaintFlags", if (r.on) 0x10 or 0x01 else 0x01)
                setTextColor(R.id.wi_name, if (r.on) 0xFF9A9CB5.toInt() else 0xFF1E2140.toInt())
                setOnClickFillInIntent(R.id.wi_row, Intent().putExtra("key", r.key))
            }
        }
        override fun getLoadingView(): RemoteViews? = null
        override fun getViewTypeCount() = 1
        override fun getItemId(pos: Int) = rows.getOrNull(pos)?.key?.hashCode()?.toLong() ?: pos.toLong()
        override fun hasStableIds() = true
    }
}

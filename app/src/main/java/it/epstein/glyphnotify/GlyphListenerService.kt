package it.epstein.glyphnotify

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.content.Context
import android.util.Log

class GlyphListenerService : NotificationListenerService() {

    // chiave notifica -> zona accesa per quella notifica
    private val active = HashMap<String, Int>()

    override fun onCreate() {
        super.onCreate()
        Log.d("GlyphNotify", "listener onCreate")
        GlyphClient.connect(this)
    }

    override fun onListenerConnected() {
        Log.d("GlyphNotify", "listener connesso al sistema")
        GlyphClient.connect(this)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        Log.d("GlyphNotify", "posted: ${sbn?.packageName}")
        handle(sbn, true)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        Log.d("GlyphNotify", "removed: ${sbn?.packageName}")
        handle(sbn, false)
    }

    private fun handle(sbn: StatusBarNotification?, posted: Boolean) {
        val n = sbn ?: return
        val key = n.key ?: return
        val rules = RuleStore.load(this)
        if (rules.isEmpty()) {
            Log.d("GlyphNotify", "nessuna regola, ignoro")
            return
        }

        val extras = n.notification?.extras
        val title = extras?.getCharSequence("android.title")?.toString() ?: ""
        val text = extras?.getCharSequence("android.text")?.toString() ?: ""
        val pkg = n.packageName ?: ""

        val rule = rules.firstOrNull { it.matches(pkg, title, text) }
        if (rule == null) {
            Log.d("GlyphNotify", "nessuna regola combacia: $pkg / $title")
            return
        }

        Log.d("GlyphNotify", "combacia zona ${rule.zone}: $pkg / $title")
        if (posted) {
            active[key] = rule.zone
            GlyphClient.setZone(rule.zone, 4095)
            GlyphClient.startKeepAlive()
        } else {
            active.remove(key)
            val stillLit = active.containsValue(rule.zone)
            if (active.isEmpty()) GlyphClient.stopKeepAlive()
            if (!stillLit) GlyphClient.setZone(rule.zone, 0)
        }
    }
}

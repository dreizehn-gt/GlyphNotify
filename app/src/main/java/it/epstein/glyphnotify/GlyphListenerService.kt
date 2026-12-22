package it.epstein.glyphnotify

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log

class GlyphListenerService : NotificationListenerService() {

    // chiave notifica -> zona accesa per quella notifica
    private val active = HashMap<String, Int>()

    override fun onCreate() {
        super.onCreate()
        Log.d("GlyphNotify", "listener onCreate")
        GlyphClient.onRefresh = { applyCurrentState() }
        GlyphClient.connect(this)
    }

    override fun onListenerConnected() {
        Log.d("GlyphNotify", "listener connesso al sistema")
        GlyphClient.connect(this)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        handle(sbn, true)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        handle(sbn, false)
    }

    private fun handle(sbn: StatusBarNotification?, posted: Boolean) {
        val n = sbn ?: return
        val key = n.key ?: return
        val rules = RuleStore.load(this)
        if (rules.isEmpty()) return

        val extras = n.notification?.extras
        val title = extras?.getCharSequence("android.title")?.toString() ?: ""
        val text = extras?.getCharSequence("android.text")?.toString() ?: ""
        val pkg = n.packageName ?: ""

        val rule = RuleMatcher.select(rules, pkg, title, text) ?: return

        if (posted) {
            active[key] = rule.zone
        } else {
            active.remove(key)
        }
        Log.d(
            "GlyphNotify",
            "${if (posted) "posted" else "removed"}: pkg=$pkg key=$key zona=${rule.zone} attive=${active.size} title='$title' text='$text'"
        )
        applyCurrentState()
    }

    // Stato corrente = unione delle zone delle notifiche attive.
    // Insieme vuoto => frame a zero e keepalive fermo.
    private fun applyCurrentState() {
        val frame = RuleMatcher.frameFor(active.values)
        GlyphClient.setColors(frame)
        if (active.isEmpty()) {
            GlyphClient.stopKeepAlive()
        } else {
            GlyphClient.startKeepAlive()
        }
        Log.d("GlyphNotify", "stato applicato: attive=${active.size} frame=${frame.contentToString()}")
    }
}

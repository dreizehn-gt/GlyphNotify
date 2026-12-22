package it.epstein.glyphnotify

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import com.nothing.thirdparty.IGlyphService

// Client singleton per il GlyphAdapter: un solo bind condiviso da
// MainActivity e dal NotificationListenerService.
object GlyphClient {

    private var glyph: IGlyphService? = null
    private var session = false

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            glyph = IGlyphService.Stub.asInterface(service)
            try {
                glyph?.register("test")
                glyph?.openSession()
                session = true
                Log.d("GlyphNotify", "GlyphClient connesso, sessione aperta")
            } catch (e: Exception) {
                session = false
                Log.d("GlyphNotify", "GlyphClient errore sessione: ${e.message}")
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            glyph = null
            session = false
        }
    }

    fun connect(context: Context): Boolean {
        if (glyph != null) return true
        val intent = Intent("com.nothing.thirdparty.IGlyphService").apply {
            component = ComponentName(
                "com.nothing.thirdparty",
                "com.nothing.thirdparty.GlyphService"
            )
        }
        return context.bindService(intent, connection, Context.BIND_AUTO_CREATE)
    }

    fun connected() = glyph != null && session

    // sonda: riscrive il frame corrente (valori identici, nessun LED cambia)
    // e riporta se il servizio risponde davvero adesso.
    fun ping(): Boolean {
        if (glyph == null || !session) return false
        return try {
            glyph?.setFrameColors(current)
            true
        } catch (_: Exception) {
            false
        }
    }

    // zones: 5 valori 0..4095
    fun setColors(zones: IntArray) {
        current = zones.copyOf()
        try {
            glyph?.setFrameColors(zones)
        } catch (_: Exception) {
        }
    }

    fun setZone(index: Int, value: Int) {
        if (index !in 0..4) return
        val z = current.copyOf()
        z[index] = value
        current = z
        Log.d("GlyphNotify", "setZone $index -> $value (frame ${z.contentToString()})")
        setColors(z)
    }

    // mappa zona -> valore attuale, tenuta dal client per non azzerare
    // zone gestite da altri quando il listener spegne la sua
    private var current = IntArray(5)

    fun offAll() {
        current = IntArray(5)
        stopKeepAlive()
        setColors(current)
    }

    // keepalive: la ROM azzera il glifo a fine animazione (ricarica,
    // notifica, flip); con il refresh periodico il frame torna subito.
    private val handler = Handler(Looper.getMainLooper())
    private var keepAlive = false

    // se impostato, il keepalive ricalcola il frame dal vivo (insieme
    // notifiche attive) invece di riscrivere un frame congelato
    var onRefresh: (() -> Unit)? = null

    private val tick = object : Runnable {
        override fun run() {
            if (!keepAlive) return
            val refresh = onRefresh
            if (refresh != null) refresh() else setColors(current)
            handler.postDelayed(this, 1000)
        }
    }

    fun startKeepAlive() {
        if (keepAlive) return
        keepAlive = true
        handler.post(tick)
    }

    fun stopKeepAlive() {
        keepAlive = false
        handler.removeCallbacks(tick)
    }
}

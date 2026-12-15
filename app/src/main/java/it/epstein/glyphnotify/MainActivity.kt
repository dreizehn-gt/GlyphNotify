package it.epstein.glyphnotify

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var rulesView: LinearLayout
    private lateinit var statusView: TextView
    private var rules = mutableListOf<Rule>()
    private var selectedZone = 0
    private lateinit var kwEdit: EditText

    private val zoneNames = listOf(
        "C fotocamera", "Apostrofo", "Cerchio", "I centrale", "Puntino"
    )
    // palette: monocromo Nothing, accento rosso
    private val bg = Color.parseColor("#FF000000")
    private val card = Color.parseColor("#FF161616")
    private val accent = Color.parseColor("#FFD71921")
    private val textMain = Color.parseColor("#FFFFFFFF")
    private val textDim = Color.parseColor("#FF7A7A7A")

    private val handler = Handler(Looper.getMainLooper())
    private val statusTick = object : Runnable {
        override fun run() {
            statusView.text = if (GlyphClient.connected())
                "Glyph: connesso" else "Glyph: non connesso"
            handler.postDelayed(this, 2000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        rules = RuleStore.load(this)
        GlyphClient.connect(this)

        val scroll = ScrollView(this).apply { setBackgroundColor(bg) }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(56, 112, 56, 112)
        }

        // header
        root.addView(TextView(this).apply {
            text = "GlyphNotify"
            textSize = 28f
            setTextColor(textMain)
            typeface = Typeface.create("sans-serif-light", Typeface.BOLD)
        })
        statusView = TextView(this).apply {
            setTextColor(textDim)
            textSize = 13f
        }
        root.addView(statusView)
        handler.post(statusTick)

        root.addView(space(24))

        root.addView(outlinedButton("Accedi alle notifiche") {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        })

        root.addView(space(28))
        root.addView(sectionLabel("Nuova regola"))

        val pkgEdit = input("package, es. com.whatsapp (vuoto = tutti)")
        kwEdit = input("parola o nome contatto (vuoto = tutti)")
        root.addView(pkgEdit)
        root.addView(kwEdit)
        root.addView(space(8))

        root.addView(outlinedButton("Scegli app installata") {
            showAppPicker { pkg ->
                pkgEdit.setText(pkg)
                Toast.makeText(this, pkg, Toast.LENGTH_SHORT).show()
            }
        }.apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        })
        root.addView(outlinedButton("Prendi nome dalla rubrica") {
            startActivityForResult(
                Intent(Intent.ACTION_PICK, ContactsContract.Contacts.CONTENT_URI), 41
            )
        }.apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        })
        root.addView(space(12))

        // selettore zona: glifo cliccabile
        val zoneLabel = TextView(this).apply {
            text = "Zona: ${zoneNames[selectedZone]}"
            setTextColor(textMain)
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
        }
        root.addView(zoneLabel)

        val picker = GlyphPickerView(this, { selectedZone }, {
            selectedZone = it
            zoneLabel.text = "Zona: ${zoneNames[selectedZone]}"
        })
        picker.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(280)
        )
        root.addView(picker)

        root.addView(space(16))
        root.addView(filledButton("Aggiungi") {
            rules.add(Rule(pkgEdit.text.toString().trim(), kwEdit.text.toString().trim(), selectedZone))
            RuleStore.save(this, rules)
            refreshRules()
            Toast.makeText(this, "regola aggiunta", Toast.LENGTH_SHORT).show()
        })

        root.addView(space(28))
        root.addView(sectionLabel("Regole attive"))

        rulesView = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(rulesView)
        refreshRules()

        root.addView(space(28))
        root.addView(sectionLabel("Test"))

        // griglia 2x3 di pulsanti test
        val grid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        fun row(vararg zones: Int) {
            val r = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            zones.forEach { z ->
                r.addView(outlinedButton(zoneNames[z]) {
                    GlyphClient.connect(this)
                    GlyphClient.setZone(z, 4095)
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        setMargins(0, 0, 12, 12)
                    }
                })
            }
            grid.addView(r)
        }
        row(0, 1, 2)
        row(3, 4)
        root.addView(grid)

        root.addView(outlinedButton("Spegni tutto") { GlyphClient.offAll() }.apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 12, 0, 0) }
        })

        scroll.addView(root)
        setContentView(scroll)
    }

    // --- helper UI ---

    private fun showAppPicker(onPick: (String) -> Unit) {
        val pm = packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(launcher, 0)
            .map { it to it.loadLabel(pm).toString() }
            .sortedWith(compareBy { it.second.lowercase() })
        val labels = apps.map { it.second }.toTypedArray()
        android.app.AlertDialog.Builder(this)
            .setTitle("Scegli app")
            .setItems(labels) { _, i -> onPick(apps[i].first.activityInfo.packageName) }
            .setNegativeButton("annulla", null)
            .show()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 41 && resultCode == RESULT_OK && data?.data != null) {
            val name = contentResolver.query(
                data.data!!,
                arrayOf(ContactsContract.Contacts.DISPLAY_NAME),
                null, null, null
            )?.use { if (it.moveToFirst()) it.getString(0) else null }
            if (name != null) {
                kwEdit.setText(name)
            } else {
                Toast.makeText(this, "contatto illeggibile", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun space(h: Int) = android.view.View(this).apply {
        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, h)
    }

    private fun sectionLabel(s: String) = TextView(this).apply {
        text = s
        setTextColor(accent)
        textSize = 14f
        letterSpacing = 0.1f
        typeface = Typeface.DEFAULT_BOLD
    }

    private fun input(hint: String) = EditText(this).apply {
        this.hint = hint
        setHintTextColor(textDim)
        setTextColor(textMain)
        textSize = 14f
        background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 16f
            setColor(card)
            setStroke(1, Color.parseColor("#FF2E2E2E"))
        }
        setPadding(32, 28, 32, 28)
    }

    private fun outlinedButton(label: String, onClick: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 14f
        setTextColor(textMain)
        background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 28f
            setColor(card)
            setStroke(1, Color.parseColor("#FF3A3A3A"))
        }
        setPadding(28, 28, 28, 28)
        setOnClickListener { onClick() }
    }

    private fun filledButton(label: String, onClick: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 14f
        setTextColor(Color.BLACK)
        background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 28f
            setColor(accent)
        }
        setPadding(28, 28, 28, 28)
        setOnClickListener { onClick() }
    }

    private fun refreshRules() {
        rulesView.removeAllViews()
        if (rules.isEmpty()) {
            rulesView.addView(TextView(this).apply {
                text = "Nessuna regola. Le notifiche non accenderanno nulla."
                setTextColor(textDim)
                textSize = 13f
            })
        }
        rules.forEachIndexed { idx, r ->
            val cardLayout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(28, 28, 28, 28)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 20f
                    setColor(card)
                    setStroke(1, Color.parseColor("#FF2A2A2A"))
                }
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(0, 0, 0, 12) }
                setOnClickListener {
                    rules.removeAt(idx)
                    RuleStore.save(this@MainActivity, rules)
                    refreshRules()
                    Toast.makeText(this@MainActivity, "regola eliminata", Toast.LENGTH_SHORT).show()
                }
            }
            val dot = android.view.View(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(accent)
                }
                layoutParams = LinearLayout.LayoutParams(36, 36).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    setMargins(0, 0, 24, 0)
                }
            }
            val info = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            info.addView(TextView(this).apply {
                text = zoneNames[r.zone].uppercase()
                setTextColor(textMain)
                textSize = 14f
                letterSpacing = 0.08f
                typeface = Typeface.DEFAULT_BOLD
            })
            val pk = if (r.pkg.isEmpty()) "tutte le app" else r.pkg
            val kw = if (r.keyword.isEmpty()) "qualsiasi testo" else "'${r.keyword}'"
            info.addView(TextView(this).apply {
                text = "$pk · $kw"
                setTextColor(textDim)
                textSize = 12f
            })
            cardLayout.addView(dot)
            cardLayout.addView(info)
            rulesView.addView(cardLayout)
        }
    }
}

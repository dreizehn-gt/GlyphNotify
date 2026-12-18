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

    // palette: monocromo Nothing, accento rosso riservato a CTA e allarmi
    object GlyphTheme {
        const val BG = 0xFF0B0B0D.toInt()
        const val SURFACE = 0xFF141417.toInt()
        const val BORDER = 0xFF26262B.toInt()
        const val TEXT = 0xFFF2F2F5.toInt()
        const val MUTED = 0xFF8E8E96.toInt()
        const val ACCENT = 0xFFD71921.toInt()
        const val GLYPH_ON = 0xFFFFFFFF.toInt()      // solo GlyphPickerView
        const val GLYPH_DIM = 0xFF2E2E34.toInt()     // solo GlyphPickerView
    }

    private lateinit var rulesView: LinearLayout
    private lateinit var statusPill: TextView
    private lateinit var grantAccessButton: Button
    private var rules = mutableListOf<Rule>()
    private var selectedZone = 0
    private lateinit var kwEdit: EditText

    private val zoneNames by lazy {
        listOf(
            getString(R.string.zone_0), getString(R.string.zone_1), getString(R.string.zone_2),
            getString(R.string.zone_3), getString(R.string.zone_4)
        )
    }
    private val bg = GlyphTheme.BG
    private val card = GlyphTheme.SURFACE
    private val accent = GlyphTheme.ACCENT
    private val textMain = GlyphTheme.TEXT
    private val textDim = GlyphTheme.MUTED

    private val handler = Handler(Looper.getMainLooper())

    private fun listenerEnabled(): Boolean =
        Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
            ?.contains(packageName) == true

    private fun refreshStatus() {
        val glyphOk = GlyphClient.ping()
        val listenerOk = listenerEnabled()
        statusPill.text = listOf(
            if (glyphOk) getString(R.string.pill_glyph_ok) else getString(R.string.pill_glyph_off),
            if (listenerOk) getString(R.string.pill_listener_ok) else getString(R.string.pill_listener_off)
        ).joinToString(" · ")
        applyPillStyle(statusPill, ok = glyphOk && listenerOk)
        grantAccessButton.visibility = if (listenerOk) android.view.View.GONE else android.view.View.VISIBLE
    }

    private val statusTick = object : Runnable {
        override fun run() {
            refreshStatus()
            handler.postDelayed(this, 2000L)
        }
    }

    override fun onResume() {
        super.onResume()
        handler.removeCallbacks(statusTick)
        handler.post(statusTick)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(statusTick)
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

        // header: titolo + pill di stato su una riga
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        header.addView(TextView(this).apply {
            text = "GlyphNotify"
            textSize = 28f
            setTextColor(textMain)
            typeface = Typeface.create("sans-serif-light", Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        statusPill = TextView(this).apply {
            textSize = 12f
            setPadding(dp(16), dp(8), dp(16), dp(8))
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { gravity = Gravity.CENTER_VERTICAL }
        }
        applyPillStyle(statusPill, ok = false)
        header.addView(statusPill)
        root.addView(header)

        root.addView(space(12))

        grantAccessButton = outlinedButton(getString(R.string.btn_notif_access)) {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        root.addView(grantAccessButton)

        root.addView(space(28))
        root.addView(sectionLabel(getString(R.string.section_new_rule)))

        val pkgEdit = input(getString(R.string.hint_package))
        kwEdit = input(getString(R.string.hint_keyword))
        // coppie campo+picker affiancate: il bottone sta accanto al suo campo
        fun row(field: EditText, button: Button) {
            val r = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            field.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            button.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT
            ).apply { setMargins(dp(8), 0, 0, 0) }
            r.addView(field)
            r.addView(button)
            root.addView(r)
            root.addView(space(8))
        }
        row(pkgEdit, outlinedButton(getString(R.string.btn_pick_app_short)) {
            showAppPicker { pkg ->
                pkgEdit.setText(pkg)
                Toast.makeText(this, pkg, Toast.LENGTH_SHORT).show()
            }
        })
        row(kwEdit, outlinedButton(getString(R.string.btn_pick_contact_short)) {
            startActivityForResult(
                Intent(Intent.ACTION_PICK, ContactsContract.Contacts.CONTENT_URI), 41
            )
        })
        root.addView(space(12))

        // selettore zona: glifo cliccabile
        val zoneLabel = TextView(this).apply {
            text = getString(R.string.zone_format, zoneNames[selectedZone])
            setTextColor(textMain)
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
        }
        root.addView(zoneLabel)

        val picker = GlyphPickerView(this, { selectedZone }, {
            selectedZone = it
            zoneLabel.text = getString(R.string.zone_format, zoneNames[selectedZone])
        })
        picker.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(320)
        )
        root.addView(picker)

        root.addView(space(16))
        root.addView(filledButton(getString(R.string.btn_add)) {
            rules.add(Rule(pkgEdit.text.toString().trim(), kwEdit.text.toString().trim(), selectedZone))
            RuleStore.save(this, rules)
            refreshRules()
            Toast.makeText(this, R.string.toast_rule_added, Toast.LENGTH_SHORT).show()
        })

        root.addView(space(28))
        root.addView(sectionLabel(getString(R.string.section_rules)))

        rulesView = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(rulesView)
        refreshRules()

        root.addView(space(28))
        root.addView(sectionLabel(getString(R.string.section_test)))

        // riga unica di 5 pill compatte, sigle con contentDescription completo
        val testRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val sigle = listOf("C", "/", "O", "I", "•")
        for (z in 0..4) {
            testRow.addView(compactPill(sigle[z], zoneNames[z]) {
                GlyphClient.connect(this)
                GlyphClient.setZone(z, 4095)
            }.apply {
                // il bullet rende più piccolo degli altri glifi a pari corpo
                if (z == 4) textSize = 16f
                layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f).apply {
                    setMargins(0, 0, if (z < 4) dp(6) else 0, 0)
                }
            })
        }
        root.addView(testRow)
        root.addView(space(8))

        root.addView(compactPill(getString(R.string.btn_all_off), getString(R.string.btn_all_off)) {
            GlyphClient.offAll()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(36)
            )
        })

        root.addView(space(28))
        // footer: semplice testo cliccabile, non un comando
        root.addView(TextView(this).apply {
            text = getString(R.string.btn_github)
            setTextColor(textDim)
            textSize = 13f
            gravity = Gravity.CENTER
            setOnClickListener {
                startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/dreizehn-gt/GlyphNotify")))
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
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
            .setTitle(getString(R.string.dialog_pick_app))
            .setItems(labels) { _, i -> onPick(apps[i].first.activityInfo.packageName) }
            .setNegativeButton(getString(R.string.btn_cancel), null)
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
                Toast.makeText(this, R.string.toast_contact_unreadable, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun space(h: Int) = android.view.View(this).apply {
        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, h)
    }

    private fun compactPill(label: String, description: String, onClick: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 13f
        setTextColor(textMain)
        contentDescription = description
        background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 18f
            setColor(GlyphTheme.SURFACE)
            setStroke(1, GlyphTheme.BORDER)
        }
        setPadding(0, 0, 0, 0)
        setOnClickListener { onClick() }
    }

    private fun applyPillStyle(pill: TextView, ok: Boolean) {
        pill.setTextColor(if (ok) GlyphTheme.TEXT else GlyphTheme.ACCENT)
        pill.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 28f
            setColor(GlyphTheme.SURFACE)
            setStroke(1, if (ok) GlyphTheme.BORDER else GlyphTheme.ACCENT)
        }
    }

    private fun sectionLabel(s: String) = TextView(this).apply {
        text = s
        setTextColor(GlyphTheme.MUTED)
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
                text = getString(R.string.no_rules)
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
                    Toast.makeText(this@MainActivity, R.string.toast_rule_deleted, Toast.LENGTH_SHORT).show()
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
            val pk = if (r.pkg.isEmpty()) getString(R.string.rule_all_apps) else r.pkg
            val kw = if (r.keyword.isEmpty()) getString(R.string.rule_any_text) else getString(R.string.rule_kw_format, r.keyword)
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

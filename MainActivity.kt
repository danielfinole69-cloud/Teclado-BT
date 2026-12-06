package com.example.tecladomousebt

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var hid: HidController
    private lateinit var statusView: TextView
    private lateinit var connectPanel: View
    private lateinit var mousePanel: View
    private lateinit var keysPanel: View
    private lateinit var deviceList: LinearLayout
    private lateinit var kbdInput: KbdEditText
    private val tabButtons = ArrayList<Button>()
    private val modButtons = HashMap<Int, Button>()

    private var abnt2 = true
    private var naturalScroll = false
    private var stickyMods = 0
    private var mouseButtons = 0
    private var currentTab = 0
    private var started = false
    private var askedPermission = false

    private val colorBg = 0xFF111418.toInt()
    private val colorBtn = 0xFF2D3748.toInt()
    private val colorActive = 0xFF3182CE.toInt()
    private val matchParent = ViewGroup.LayoutParams.MATCH_PARENT
    private val wrapContent = ViewGroup.LayoutParams.WRAP_CONTENT

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("cfg", MODE_PRIVATE)
        abnt2 = prefs.getBoolean("abnt2", true)
        naturalScroll = prefs.getBoolean("natural", false)
        buildUi()
        hid = HidController(this) { msg ->
            runOnUiThread {
                statusView.text = msg
                refreshDevices()
            }
        }
        ensureStarted()
    }

    override fun onResume() {
        super.onResume()
        if (::hid.isInitialized) ensureStarted()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::hid.isInitialized) hid.stop()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        ensureStarted()
    }

    private fun ensureStarted() {
        if (started) return
        if (Build.VERSION.SDK_INT >= 31 &&
            checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) {
            if (!askedPermission) {
                askedPermission = true
                requestPermissions(
                    arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_ADVERTISE),
                    10
                )
            } else {
                statusView.text = "Permissão de Bluetooth negada. Libere nas configurações do app."
            }
            return
        }
        if (!hid.isBluetoothOn()) {
            statusView.text = "Ligue o Bluetooth e volte ao app"
            return
        }
        started = true
        statusView.text = "Registrando teclado e mouse…"
        hid.start()
        refreshDevices()
    }

    // ---------- Interface ----------

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun makeButton(label: String, bg: Int = colorBtn, onClick: (() -> Unit)? = null): Button {
        val b = Button(this)
        b.text = label
        b.isAllCaps = false
        b.textSize = 13f
        b.setTextColor(Color.WHITE)
        val d = GradientDrawable()
        d.setColor(bg)
        d.cornerRadius = dp(10).toFloat()
        b.background = d
        b.minWidth = 0
        b.minimumWidth = 0
        b.minHeight = 0
        b.minimumHeight = dp(46)
        b.setPadding(dp(4), dp(4), dp(4), dp(4))
        if (onClick != null) b.setOnClickListener { onClick() }
        return b
    }

    private fun setActive(b: Button, on: Boolean) {
        val d = b.background as? GradientDrawable
        d?.setColor(if (on) colorActive else colorBtn)
    }

    private fun row(vararg views: View): LinearLayout {
        val r = LinearLayout(this)
        r.orientation = LinearLayout.HORIZONTAL
        for (v in views) {
            val lp = LinearLayout.LayoutParams(0, wrapContent, 1f)
            lp.setMargins(dp(3), dp(3), dp(3), dp(3))
            r.addView(v, lp)
        }
        return r
    }

    private fun buildUi() {
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(colorBg)

        statusView = TextView(this)
        statusView.setTextColor(Color.WHITE)
        statusView.textSize = 14f
        statusView.setPadding(dp(12), dp(10), dp(12), dp(6))
        statusView.text = "Iniciando…"
        root.addView(statusView, LinearLayout.LayoutParams(matchParent, wrapContent))

        val tabs = LinearLayout(this)
        tabs.orientation = LinearLayout.HORIZONTAL
        val names = listOf("Conectar", "Mouse", "Teclado")
        for ((i, n) in names.withIndex()) {
            val b = makeButton(n) { showTab(i) }
            tabButtons.add(b)
            val lp = LinearLayout.LayoutParams(0, wrapContent, 1f)
            lp.setMargins(dp(3), dp(3), dp(3), dp(3))
            tabs.addView(b, lp)
        }
        root.addView(tabs, LinearLayout.LayoutParams(matchParent, wrapContent))

        connectPanel = buildConnectPanel()
        mousePanel = buildMousePanel()
        keysPanel = buildKeysPanel()

        val frame = FrameLayout(this)
        frame.addView(connectPanel, matchParent, matchParent)
        frame.addView(mousePanel, matchParent, matchParent)
        frame.addView(keysPanel, matchParent, matchParent)
        root.addView(frame, LinearLayout.LayoutParams(matchParent, 0, 1f))

        setContentView(root)
        showTab(0)
    }

    private fun showTab(i: Int) {
        currentTab = i
        connectPanel.visibility = if (i == 0) View.VISIBLE else View.GONE
        mousePanel.visibility = if (i == 1) View.VISIBLE else View.GONE
        keysPanel.visibility = if (i == 2) View.VISIBLE else View.GONE
        for ((idx, b) in tabButtons.withIndex()) setActive(b, idx == i)
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        if (i == 2) {
            kbdInput.requestFocus()
            kbdInput.post { imm.showSoftInput(kbdInput, InputMethodManager.SHOW_IMPLICIT) }
        } else {
            imm.hideSoftInputFromWindow(kbdInput.windowToken, 0)
        }
        if (i == 0) refreshDevices()
    }

    private fun layoutLabel(): String = "Layout do teclado do PC: " + (if (abnt2) "ABNT2 (toque para trocar)" else "US (toque para trocar)")
    private fun scrollLabel(): String = "Rolagem com 2 dedos: " + (if (naturalScroll) "invertida" else "normal") + " (toque para trocar)"

    private fun buildConnectPanel(): View {
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(8), dp(8), dp(8), dp(16))

        val help = TextView(this)
        help.setTextColor(0xFFCBD5E0.toInt())
        help.textSize = 14f
        help.text = "1) Toque em “Tornar visível”.\n" +
            "2) No PC ou tablet, abra o Bluetooth e pareie com este aparelho.\n" +
            "3) Volte aqui e toque no nome do PC na lista abaixo."
        help.setPadding(dp(4), dp(4), dp(4), dp(8))
        col.addView(help)

        col.addView(row(makeButton("Tornar visível") { makeDiscoverable() }, makeButton("Atualizar lista") { refreshDevices() }))

        deviceList = LinearLayout(this)
        deviceList.orientation = LinearLayout.VERTICAL
        col.addView(deviceList, LinearLayout.LayoutParams(matchParent, wrapContent))

        col.addView(row(makeButton("Desconectar") { hid.disconnect() }))

        val layoutBtn = makeButton(layoutLabel())
        layoutBtn.setOnClickListener {
            abnt2 = !abnt2
            getSharedPreferences("cfg", MODE_PRIVATE).edit().putBoolean("abnt2", abnt2).apply()
            layoutBtn.text = layoutLabel()
        }
        col.addView(row(layoutBtn))

        val scrollBtn = makeButton(scrollLabel())
        scrollBtn.setOnClickListener {
            naturalScroll = !naturalScroll
            getSharedPreferences("cfg", MODE_PRIVATE).edit().putBoolean("natural", naturalScroll).apply()
            scrollBtn.text = scrollLabel()
        }
        col.addView(row(scrollBtn))

        val sv = ScrollView(this)
        sv.addView(col)
        return sv
    }

    private fun refreshDevices() {
        if (!::deviceList.isInitialized) return
        deviceList.removeAllViews()
        if (!started) return
        val list = try {
            hid.bondedDevices()
        } catch (e: SecurityException) {
            emptyList()
        }
        if (list.isEmpty()) {
            val t = TextView(this)
            t.setTextColor(0xFF718096.toInt())
            t.text = "Nenhum dispositivo pareado ainda."
            t.setPadding(dp(4), dp(8), dp(4), dp(8))
            deviceList.addView(t)
        }
        for (d in list) {
            val name = try {
                d.name ?: d.address
            } catch (e: SecurityException) {
                d.address
            }
            val b = makeButton("Conectar em: $name") {
                statusView.text = "Conectando a $name…"
                hid.connect(d)
            }
            val lp = LinearLayout.LayoutParams(matchParent, wrapContent)
            lp.setMargins(dp(3), dp(3), dp(3), dp(3))
            deviceList.addView(b, lp)
        }
    }

    private fun makeDiscoverable() {
        try {
            val i = Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE)
            i.putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 300)
            startActivity(i)
        } catch (e: Exception) {
            statusView.text = "Não consegui abrir a tela de visibilidade"
        }
    }

    private fun mouseBtn(label: String, bit: Int): Button {
        val b = makeButton(label)
        b.setOnTouchListener { _, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    mouseButtons = mouseButtons or bit
                    hid.mouseReport(mouseButtons, 0, 0, 0)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    mouseButtons = mouseButtons and bit.inv()
                    hid.mouseReport(mouseButtons, 0, 0, 0)
                }
            }
            true
        }
        return b
    }

    private fun buildMousePanel(): View {
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL

        val pad = TouchPad(
            this,
            { dx, dy -> hid.mouseMove(mouseButtons, dx, dy) },
            { t -> hid.mouseReport(mouseButtons, 0, 0, if (naturalScroll) -t else t) },
            { which ->
                val bit = if (which == 2) 2 else 1
                hid.mouseReport(mouseButtons or bit, 0, 0, 0)
                hid.mouseReport(mouseButtons, 0, 0, 0)
            }
        )
        val lp = LinearLayout.LayoutParams(matchParent, 0, 1f)
        lp.setMargins(dp(6), dp(6), dp(6), dp(6))
        col.addView(pad, lp)

        col.addView(row(mouseBtn("Esquerdo", 1), mouseBtn("Meio", 4), mouseBtn("Direito", 2)))

        var locked = false
        val lockBtn = makeButton("Segurar clique (arrastar)")
        lockBtn.setOnClickListener {
            locked = !locked
            mouseButtons = if (locked) (mouseButtons or 1) else (mouseButtons and 1.inv())
            hid.mouseReport(mouseButtons, 0, 0, 0)
            setActive(lockBtn, locked)
        }
        col.addView(row(lockBtn))
        return col
    }

    // ---------- Teclado ----------

    private fun press(usage: Int, mod: Int = 0) {
        hid.keyboardReport(mod or stickyMods, usage)
        hid.keyboardReport(0)
        if (stickyMods != 0) {
            stickyMods = 0
            refreshMods()
        }
    }

    private fun pressMod(mod: Int) {
        hid.keyboardReport(mod or stickyMods)
        hid.keyboardReport(0)
        if (stickyMods != 0) {
            stickyMods = 0
            refreshMods()
        }
    }

    private fun typeText(s: String) {
        for (c in s) {
            for (st in Keys.strokes(c, abnt2)) press(st.usage, st.mod)
        }
    }

    private fun handleKeyEvent(ev: KeyEvent): Boolean {
        val usage = Keys.usageForKeyCode(ev.keyCode) ?: return false
        press(usage, Keys.modsFromMeta(ev.metaState))
        return true
    }

    private fun refreshMods() {
        for ((mod, b) in modButtons) setActive(b, (stickyMods and mod) != 0)
    }

    private fun modToggle(label: String, mod: Int): Button {
        val b = makeButton(label)
        b.setOnClickListener {
            stickyMods = stickyMods xor mod
            refreshMods()
        }
        modButtons[mod] = b
        return b
    }

    private fun keyBtn(label: String, usage: Int, mod: Int = 0): Button =
        makeButton(label) { press(usage, mod) }

    private fun buildKeysPanel(): View {
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(6), dp(6), dp(6), dp(12))

        kbdInput = KbdEditText(
            this,
            { s -> typeText(s) },
            { n -> repeat(n) { press(0x2A) } },
            { ev -> handleKeyEvent(ev) }
        )
        kbdInput.hint = "Toque aqui e digite"
        kbdInput.setHintTextColor(0xFF718096.toInt())
        kbdInput.setTextColor(Color.WHITE)
        val bgd = GradientDrawable()
        bgd.setColor(0xFF1A202C.toInt())
        bgd.cornerRadius = dp(10).toFloat()
        bgd.setStroke(dp(1), 0xFF4A5568.toInt())
        kbdInput.background = bgd
        kbdInput.setPadding(dp(12), dp(12), dp(12), dp(12))
        val lp = LinearLayout.LayoutParams(matchParent, wrapContent)
        lp.setMargins(dp(3), dp(3), dp(3), dp(8))
        col.addView(kbdInput, lp)

        col.addView(row(keyBtn("Esc", 0x29), keyBtn("Tab", 0x2B), keyBtn("Apagar", 0x2A), keyBtn("Del", 0x4C), keyBtn("Enter", 0x28)))
        col.addView(row(keyBtn("←", 0x50), keyBtn("↑", 0x52), keyBtn("↓", 0x51), keyBtn("→", 0x4F)))
        col.addView(row(keyBtn("Home", 0x4A), keyBtn("End", 0x4D), keyBtn("PgUp", 0x4B), keyBtn("PgDn", 0x4E)))
        col.addView(row(modToggle("Ctrl", Keys.CTRL), modToggle("Alt", Keys.ALT), modToggle("Shift", Keys.SHIFT), modToggle("Win", Keys.GUI)))
        col.addView(row(keyBtn("Ctrl+C", 0x06, Keys.CTRL), keyBtn("Ctrl+V", 0x19, Keys.CTRL), keyBtn("Ctrl+X", 0x1B, Keys.CTRL), keyBtn("Ctrl+A", 0x04, Keys.CTRL), keyBtn("Ctrl+Z", 0x1D, Keys.CTRL)))
        col.addView(row(keyBtn("Alt+Tab", 0x2B, Keys.ALT), makeButton("Tecla Win") { pressMod(Keys.GUI) }, keyBtn("PrtSc", 0x46), keyBtn("Ins", 0x49)))
        for (r in 0 until 2) {
            val views = (1..6).map { i -> val n = r * 6 + i; keyBtn("F$n", 0x3A + n - 1) }
            col.addView(row(*views.toTypedArray()))
        }

        val sv = ScrollView(this)
        sv.addView(col)
        return sv
    }

    // Teclado físico (ex.: no DeX): repassa as teclas para o PC
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (currentTab != 0 && ::hid.isInitialized && hid.host != null &&
            event.deviceId != KeyCharacterMap.VIRTUAL_KEYBOARD
        ) {
            val usage = Keys.usageForKeyCode(event.keyCode)
            if (usage != null) {
                if (event.action == KeyEvent.ACTION_DOWN) {
                    hid.keyboardReport(Keys.modsFromMeta(event.metaState) or stickyMods, usage)
                } else if (event.action == KeyEvent.ACTION_UP) {
                    hid.keyboardReport(0)
                }
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }
}

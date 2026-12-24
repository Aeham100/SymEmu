// DevicesActivity.kt: My Devices: the phones on this device, all the ones that can be added, and the ways to add them.
package com.symemu.android

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout

class DevicesActivity : PhoneScreen() {
    private lateinit var list: LinearLayout
    private val open = HashSet<String>()        // the expanded groups

    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        saved?.getStringArrayList("open")?.let { open += it }
        list = ui.column()
        show(tr(R.string.my_devices), tr(R.string.home_sub), body = list)
    }

    override fun onSaveInstanceState(o: Bundle) { super.onSaveInstanceState(o); o.putStringArrayList("open", ArrayList(open)) }

    override fun refresh() {
        list.removeAllViews()
        val mine = mine()
        list.addView(ui.head(tr(R.string.on_device)))
        for (m in mine) list.addView(card(m, true))
        if (mine.none { it.needsFirmware }) list.addView(ui.text(tr(R.string.home_empty), 14f, ui.c.dim).apply { setPadding(ui.dp(6), ui.dp(4), ui.dp(6), ui.dp(8)) })
        list.addView(ui.button(tr(R.string.add_package), primary = true) { pick() }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(6) })
        list.addView(ui.button(tr(R.string.builder)) { startActivity(Intent(this, BuilderActivity::class.java)) }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(10) })
        list.addView(ui.head(tr(R.string.can_add)))
        for (g in Phones.groups) {
            val l = Phones.all.filter { it.group == g && it.needsFirmware && it !in mine }
            if (l.isEmpty()) continue
            list.addView(groupRow(g, l))
            if (g.name in open) for (m in l) list.addView(card(m, false))
        }
    }

    private fun groupRow(g: Group, l: List<PhoneModel>): View = ui.row().apply {
        val on = g.name in open
        val t = ui.column()
        t.addView(ui.text(g.label, 16f, bold = true))
        t.addView(ui.text(l.joinToString { it.name.removePrefix(it.maker + " ") }, 12.5f, ui.c.dim).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
        addView(t, LinearLayout.LayoutParams(0, -2, 1f))
        addView(ui.text(if (on) "▴" else "▾", 18f, ui.c.dim), LinearLayout.LayoutParams(-2, -2).apply { marginStart = ui.dp(12) })
        setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(12))
        background = ui.pressable(ui.c.card, 14, ui.c.line)
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(8) }
        contentDescription = "${g.label}, ${l.size}, " + tr(if (on) R.string.expanded else R.string.collapsed)
        setOnClickListener { if (!open.remove(g.name)) open += g.name; refresh() }
    }

    private fun card(m: PhoneModel, installed: Boolean): View = ui.row().apply {
        setPadding(ui.dp(10), ui.dp(10), ui.dp(14), ui.dp(10))
        background = ui.pressable(ui.c.card, 14, ui.c.line)
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(8) }
        addView(ImageView(context).apply { setImageDrawable(PhoneArt(m, ui.c)) }, LinearLayout.LayoutParams(ui.dp(52), ui.dp(64)))
        val t = ui.column()
        t.setPaddingRelative(ui.dp(12), 0, 0, 0)
        t.addView(ui.text(m.name, 17f, bold = true))
        t.addView(ui.text(m.os, 13f, ui.c.dim))
        t.addView(ui.text(m.proof.short + (if (installed) "" else " · " + m.way), 12.5f, ui.c.proof(m.proof), bold = true))
        addView(t, LinearLayout.LayoutParams(0, -2, 1f))
        setOnClickListener { details(m) }
    }
}

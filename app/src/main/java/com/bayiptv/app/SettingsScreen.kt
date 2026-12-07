package com.bayiptv.app

import android.text.InputType
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.appcompat.app.AlertDialog

class SettingsScreen(private val act: MainActivity) {
    private val store get() = act.store

    fun build(): View {
        val body = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(act.dp(18), act.dp(12), act.dp(18), act.dp(32))
        }
        val active = store.active()
        header(body, R.string.profiles)
        store.profiles().forEach { p ->
            val kind = act.getString(if (p.kind == Profile.XTREAM) R.string.kind_xtream else if (p.kind == Profile.M3U) R.string.kind_m3u else R.string.kind_file)
            row(body, p.name + if (p.id == active?.id) "  ·  " + act.getString(R.string.active) else "", kind) { profileMenu(p) }
        }
        row(body, act.getString(R.string.add_source), act.getString(R.string.add_source_sub)) { Sources.choose(act) }

        header(body, R.string.parental)
        row(body, act.getString(if (store.hasPin()) R.string.pin_change else R.string.pin_set), act.getString(R.string.pin_sub)) { withPin { newPin() } }
        if (store.hasPin()) {
            row(body, act.getString(R.string.locked_categories), act.getString(R.string.locked_count, store.lockedGroups().size)) { withPin { lockCategories() } }
            row(body, act.getString(if (Session.unlocked) R.string.lock_now else R.string.unlock), act.getString(R.string.unlock_sub)) {
                if (Session.unlocked) setUnlocked(false) else askPin { setUnlocked(true) }
            }
            row(body, act.getString(R.string.pin_remove), "") {
                askPin {
                    store.setPin(null)
                    setUnlocked(false)
                }
            }
        }

        header(body, R.string.about)
        row(body, "BAYIPTV ${BuildConfig.VERSION_NAME}", act.getString(R.string.disclaimer)) {}
        return ScrollView(act).apply { addView(body) }
    }

    private fun header(body: LinearLayout, res: Int) {
        body.addView(act.label(act.getString(res).uppercase(), 11f, Palette.ACCENT, true).apply {
            letterSpacing = 0.18f
            setPadding(act.dp(4), act.dp(18), 0, act.dp(8))
        })
    }

    private fun row(body: LinearLayout, title: String, sub: String, action: () -> Unit) {
        val box = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(act.dp(16), act.dp(14), act.dp(16), act.dp(14))
            pressable(Palette.PANEL, 14)
            setOnClickListener { action() }
        }
        box.addView(act.label(title, 14f, Palette.TEXT, true))
        if (sub.isNotEmpty()) box.addView(act.label(sub, 12f, Palette.MUTED).apply { setPadding(0, act.dp(3), 0, 0) })
        body.addView(box, lp(MATCH, WRAP).apply { bottomMargin = act.dp(8) })
    }

    private fun profileMenu(p: Profile) {
        val options = listOf(R.string.profile_use, R.string.profile_refresh, R.string.profile_delete).map { act.getString(it) }
        act.pickList(p.name, options) { which ->
            when (which) {
                0 -> act.switchProfile(p)
                1 -> if (p.kind == Profile.FILE) act.toast(act.getString(R.string.refresh_file)) else Importer.run(act, p)
                else -> AlertDialog.Builder(act).setMessage(act.getString(R.string.delete_confirm, p.name))
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(R.string.profile_delete) { _, _ ->
                        store.deleteProfile(p.id)
                        Session.clear()
                        act.reload()
                    }.show()
            }
        }
    }

    private fun pinField(hint: Int) = act.field(act.getString(hint), InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD)

    private fun askPin(then: () -> Unit) {
        val input = pinField(R.string.pin_current)
        act.form(act.getString(R.string.parental), listOf(input), act.getString(android.R.string.ok)) {
            if (store.checkPin(input.text.toString())) {
                then()
                true
            } else {
                input.error = act.getString(R.string.pin_wrong)
                false
            }
        }
    }

    private fun withPin(then: () -> Unit) = if (store.hasPin()) askPin(then) else then()

    private fun newPin() {
        val input = pinField(R.string.pin_new)
        act.form(act.getString(R.string.pin_set), listOf(input), act.getString(R.string.save)) {
            val pin = input.text.toString()
            if (pin.length < 4) {
                input.error = act.getString(R.string.pin_short)
                false
            } else {
                store.setPin(pin)
                setUnlocked(false)
                true
            }
        }
    }

    private fun lockCategories() {
        val groups = Session.items.map { it.group }.distinct()
        val locked = store.lockedGroups().toMutableSet()
        val checked = BooleanArray(groups.size) { groups[it] in locked }
        AlertDialog.Builder(act).setTitle(R.string.locked_categories)
            .setMultiChoiceItems(groups.toTypedArray(), checked) { _, i, on -> if (on) locked += groups[i] else locked -= groups[i] }
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.save) { _, _ ->
                store.setLockedGroups(locked)
                setUnlocked(false)
            }.show()
    }

    private fun setUnlocked(value: Boolean) {
        Session.unlocked = value
        Session.refresh(store)
        act.show(MainActivity.SETTINGS)
    }
}

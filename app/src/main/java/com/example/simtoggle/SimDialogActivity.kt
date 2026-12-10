package com.example.simtoggle

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

class SimDialogActivity : Activity() {

    private val prefs by lazy { getSharedPreferences("sim_prefs", MODE_PRIVATE) }

    // Names hidden from the list. STC is hidden by default.
    private fun hiddenNames(): Set<String> =
        prefs.getStringSet("hidden", setOf("STC")) ?: setOf("STC")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (checkSelfPermission(Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.READ_PHONE_STATE), 1)
        } else build()
    }

    override fun onRequestPermissionsResult(code: Int, p: Array<out String>, r: IntArray) {
        if (r.firstOrNull() == PackageManager.PERMISSION_GRANTED) build() else finish()
    }

    private fun build() {
        val sm = getSystemService(SubscriptionManager::class.java)
        val hidden = hiddenNames()
        val subs = allSubs(sm).filter { (it.displayName?.toString() ?: "") !in hidden }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(64, 48, 64, 32)
        }
        root.addView(TextView(this).apply { text = "SIM cards"; textSize = 20f })

        if (subs.isEmpty()) {
            root.addView(TextView(this).apply { text = "No SIMs found"; setPadding(0, 32, 0, 0) })
        }
        subs.forEach { info ->
            val name = info.displayName?.toString() ?: "SIM"
            val sw = Switch(this).apply {
                text = name
                textSize = 16f
                setPadding(0, 32, 0, 32)
                isChecked = isOn(info)
            }
            sw.setOnLongClickListener {
                prefs.edit().putStringSet("hidden", hidden + name).apply()
                Toast.makeText(this, "$name hidden", Toast.LENGTH_SHORT).show()
                finish()
                true
            }
            sw.setOnCheckedChangeListener { btn, checked ->
                if (!setSim(sm, info.subscriptionId, checked)) {
                    btn.setOnCheckedChangeListener(null)
                    sw.isChecked = !checked
                    Toast.makeText(
                        this,
                        "Android blocks this. Use the \"Use this SIM\" switch on this page.",
                        Toast.LENGTH_LONG
                    ).show()
                    openSimPage(info.subscriptionId)
                    finish()
                }
            }
            root.addView(sw)
        }
        setContentView(root)
    }

    private fun openSimPage(subId: Int) {
        val intent = Intent(Settings.ACTION_NETWORK_OPERATOR_SETTINGS).apply {
            putExtra("android.provider.extra.SUB_ID", subId)
            putExtra("sub_id", subId)
            putExtra("subscription", subId)
            putExtra("android.telephony.extra.SUBSCRIPTION_INDEX", subId)
        }
        try {
            startActivity(intent)
        } catch (t: Throwable) {
            startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS))
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun allSubs(sm: SubscriptionManager): List<SubscriptionInfo> = try {
        sm.javaClass.getMethod("getAllSubscriptionInfoList").invoke(sm) as List<SubscriptionInfo>
    } catch (t: Throwable) {
        sm.activeSubscriptionInfoList ?: emptyList()
    }

    private fun isOn(info: SubscriptionInfo): Boolean = try {
        info.javaClass.getMethod("areUiccApplicationsEnabled").invoke(info) as Boolean
    } catch (t: Throwable) {
        true
    }

    private fun setSim(sm: SubscriptionManager, subId: Int, enable: Boolean): Boolean = try {
        sm.javaClass.getMethod(
            "setUiccApplicationsEnabled", Int::class.javaPrimitiveType, Boolean::class.javaPrimitiveType
        ).invoke(sm, subId, enable)
        true
    } catch (t: Throwable) {
        false
    }
}

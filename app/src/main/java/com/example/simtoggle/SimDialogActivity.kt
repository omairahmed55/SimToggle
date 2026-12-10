package com.example.simtoggle

import android.app.AlertDialog
import android.app.PendingIntent
import android.content.Context
import android.content.ContextThemeWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.Toast

class SimTileService : TileService() {

    private val prefs by lazy { getSharedPreferences("sim_prefs", Context.MODE_PRIVATE) }

    override fun onStartListening() {
        qsTile?.apply {
            state = Tile.STATE_INACTIVE
            label = "SIM Toggle"
            updateTile()
        }
    }

    override fun onClick() {
        if (checkSelfPermission(android.Manifest.permission.READ_PHONE_STATE)
            != PackageManager.PERMISSION_GRANTED
        ) {
            // First time only: open the app screen to ask for permission
            launch(Intent(this, SimDialogActivity::class.java), 0)
            return
        }
        showDialog(buildDialog())
    }

    private fun buildDialog(): AlertDialog {
        val ctx = ContextThemeWrapper(this, android.R.style.Theme_DeviceDefault_Light_Dialog_Alert)
        val sm = getSystemService(SubscriptionManager::class.java)
        val hidden = prefs.getStringSet("hidden", setOf("STC")) ?: setOf("STC")
        val subs = allSubs(sm).filter { (it.displayName?.toString() ?: "") !in hidden }

        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(64, 24, 64, 8)
        }

        subs.forEach { info ->
            val name = info.displayName?.toString() ?: "SIM"
            val sw = Switch(ctx).apply {
                text = name
                textSize = 16f
                setPadding(0, 32, 0, 32)
                isChecked = isOn(info)
            }
            sw.setOnLongClickListener {
                prefs.edit().putStringSet("hidden", hidden + name).apply()
                Toast.makeText(this, "$name hidden", Toast.LENGTH_SHORT).show()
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
                    launch(simPageIntent(info.subscriptionId), info.subscriptionId)
                }
            }
            root.addView(sw)
        }

        return AlertDialog.Builder(ctx)
            .setTitle("SIM cards")
            .setView(root)
            .setPositiveButton("Close", null)
            .create()
    }

    private fun simPageIntent(subId: Int) = Intent(Settings.ACTION_NETWORK_OPERATOR_SETTINGS).apply {
        putExtra("android.provider.extra.SUB_ID", subId)
        putExtra("sub_id", subId)
        putExtra("subscription", subId)
        putExtra("android.telephony.extra.SUBSCRIPTION_INDEX", subId)
    }

    private fun launch(intent: Intent, requestCode: Int) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            val pi = PendingIntent.getActivity(
                this, requestCode, intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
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

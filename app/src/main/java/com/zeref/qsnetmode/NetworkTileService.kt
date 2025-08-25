package com.zeref.qsnetmode

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import android.util.Log

class NetworkTileService : TileService() {

    private var is2G: Boolean? = null

    override fun onStartListening() {
        super.onStartListening()
        is2G = detectIs2G()
        applyTileUi(is2G)
    }

    override fun onClick() {
        super.onClick()
        val current = is2G ?: detectIs2G()
        val targetIs2G = !current

        val ok = if (targetIs2G) force2G() else forceLTE()
        if (!ok) {
            qsTile.state = Tile.STATE_UNAVAILABLE
            qsTile.subtitle = "Switch failed"
            qsTile.updateTile()
            return
        }
        is2G = targetIs2G
        applyTileUi(is2G)
    }

    private fun applyTileUi(is2g: Boolean?) {
        val tile = qsTile
        when (is2g) {
            true -> {
                tile.label = "2G (SIM2)"
                tile.subtitle = "GSM Only"
                tile.state = Tile.STATE_ACTIVE
                tile.icon = Icon.createWithResource(this, R.drawable.ic_net_2g)
            }
            false -> {
                tile.label = "4.5G (SIM2)"
                tile.subtitle = "LTE/WCDMA/GSM"
                tile.state = Tile.STATE_ACTIVE
                tile.icon = Icon.createWithResource(this, R.drawable.ic_net_4g)
            }
            null -> {
                tile.label = "Net Mode (SIM2)"
                tile.subtitle = "Reading..."
                tile.state = Tile.STATE_INACTIVE
            }
        }
        tile.updateTile()
    }

    // --- SIM2 helpers ---
    private fun getSim2SubId(): Int {
        val sm = getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as SubscriptionManager
        val info: SubscriptionInfo? = try {
            sm.getActiveSubscriptionInfoForSimSlotIndex(1) // SIM2 = slotIndex 1
        } catch (t: Throwable) { null }
        return info?.subscriptionId ?: SubscriptionManager.getDefaultDataSubscriptionId()
    }

    // Detect mode by reading global settings keys (approximation)
    private fun detectIs2G(): Boolean {
        val subId = getSim2SubId()
        val keys = listOf(
            "preferred_network_mode$subId",
            "preferred_network_mode2",
            "preferred_network_mode"
        )
        for (k in keys) {
            val r = Shell.su("settings get global $k")
            val v = r.out.trim().toIntOrNull()
            if (v != null && v != -1) {
                Log.d("QS2G4G_TM", "detect key=$k val=$v")
                return v == 1
            }
        }
        // Fallback heuristic: if current RAT is LTE -> not 2G
        val tm = (getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager)
            .createForSubscriptionId(subId)
        val rat = tm.dataNetworkType
        return rat == TelephonyManager.NETWORK_TYPE_GPRS ||
               rat == TelephonyManager.NETWORK_TYPE_EDGE ||
               rat == TelephonyManager.NETWORK_TYPE_GSM
    }

    // --- Switchers ---
    @SuppressLint("SoonBlockedPrivateApi")
    private fun force2G(): Boolean {
        val subId = getSim2SubId()
        // Try API bitmask first (requires privileged permission; may fail but try)
        val tm = (getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager)
            .createForSubscriptionId(subId)
        try {
            val m = TelephonyManager::class.java.methods.firstOrNull { it.name == "setPreferredNetworkTypeBitmask" }
            if (m != null) {
                val mask =
                    TelephonyManager.NETWORK_TYPE_BITMASK_GSM or
                    TelephonyManager.NETWORK_TYPE_BITMASK_GPRS or
                    TelephonyManager.NETWORK_TYPE_BITMASK_EDGE
                if (m.parameterTypes.firstOrNull() == java.lang.Long.TYPE) {
                    m.invoke(tm, mask)
                } else {
                    m.invoke(tm, mask.toInt())
                }
                Log.d("QS2G4G_TM", "API bitmask set to 2G mask=$mask")
                return true
            }
        } catch (t: Throwable) {
            Log.w("QS2G4G_TM", "API bitmask 2G failed: ${t.message}")
        }

        // Root fallbacks: write known keys for SIM2
        val cmds = listOf(
            "settings put global preferred_network_mode$subId 1",
            "settings put global preferred_network_mode2 1",
            "settings put global preferred_network_mode 1"
        )
        for (c in cmds) {
            val r = Shell.su(c)
            Log.d("QS2G4G_TM", "su '$c' code=${r.code} out='${r.out}' err='${r.err}'")
            if (r.code == 0) return true
        }
        return false
    }

    @SuppressLint("SoonBlockedPrivateApi")
    private fun forceLTE(): Boolean {
        val subId = getSim2SubId()
        val tm = (getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager)
            .createForSubscriptionId(subId)
        // Try public bitmask (may need privileged)
        try {
            val m = TelephonyManager::class.java.methods.firstOrNull { it.name == "setPreferredNetworkTypeBitmask" }
            if (m != null) {
                val mask =
                    TelephonyManager.NETWORK_TYPE_BITMASK_LTE or
                    TelephonyManager.NETWORK_TYPE_BITMASK_UMTS or
                    TelephonyManager.NETWORK_TYPE_BITMASK_HSPA or
                    TelephonyManager.NETWORK_TYPE_BITMASK_HSPAP or
                    TelephonyManager.NETWORK_TYPE_BITMASK_HSDPA or
                    TelephonyManager.NETWORK_TYPE_BITMASK_HSUPA or
                    TelephonyManager.NETWORK_TYPE_BITMASK_WCDMA or
                    TelephonyManager.NETWORK_TYPE_BITMASK_GSM or
                    TelephonyManager.NETWORK_TYPE_BITMASK_EDGE or
                    TelephonyManager.NETWORK_TYPE_BITMASK_GPRS
                if (m.parameterTypes.firstOrNull() == java.lang.Long.TYPE) {
                    m.invoke(tm, mask)
                } else {
                    m.invoke(tm, mask.toInt())
                }
                Log.d("QS2G4G_TM", "API bitmask set to LTE-auto mask=$mask")
                return true
            }
        } catch (t: Throwable) {
            Log.w("QS2G4G_TM", "API bitmask LTE failed: ${t.message}")
        }

        // Root fallbacks: try typical Xiaomi/MIUI values (9, 11, 10)
        val keys = listOf(
            "preferred_network_mode$subId",
            "preferred_network_mode2",
            "preferred_network_mode"
        )
        val vals = listOf(9, 11, 10)
        val cmds = buildList {
            for (k in keys) for (v in vals) add("settings put global $k $v")
        }
        for (c in cmds) {
            val r = Shell.su(c)
            Log.d("QS2G4G_TM", "su '$c' code=${r.code} out='${r.out}' err='${r.err}'")
            if (r.code == 0) return true
        }
        return false
    }
}

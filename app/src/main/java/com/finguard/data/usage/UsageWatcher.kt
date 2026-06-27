package com.finguard.data.usage

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process

interface UsageStatsSource {
    fun isPermissionGranted(): Boolean
    fun getRecentForegroundPackage(lookbackMs: Long): String?
}

class UsageWatcher(private val cooldownMs: Long = DEFAULT_COOLDOWN_MS) {

    private val lastFiredAt = mutableMapOf<String, Long>()

    fun check(source: UsageStatsSource, nowMs: Long = System.currentTimeMillis()): String? {
        if (!source.isPermissionGranted()) return null
        val pkg = source.getRecentForegroundPackage(FOREGROUND_LOOKBACK_MS) ?: return null
        if (pkg !in TARGET_PACKAGES) return null
        val last = lastFiredAt[pkg]
        if (last != null && nowMs - last < cooldownMs) return null
        lastFiredAt[pkg] = nowMs
        return pkg
    }

    companion object {
        const val DEFAULT_COOLDOWN_MS = 4L * 60L * 60L * 1000L
        private const val FOREGROUND_LOOKBACK_MS = 3_000L

        val TARGET_PACKAGES: Set<String> = setOf(
            "in.swiggy.android",
            "app.zomato",
            "com.amazon.mShop.android.shopping",
            "com.grofers.customerapp"
        )
    }
}

class AndroidUsageStatsSource(private val context: Context) : UsageStatsSource {

    override fun isPermissionGranted(): Boolean {
        val am = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = am.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    override fun getRecentForegroundPackage(lookbackMs: Long): String? {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()
        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - lookbackMs, now)
        return stats
            ?.filter { it.lastTimeUsed > 0L }
            ?.maxByOrNull { it.lastTimeUsed }
            ?.packageName
    }
}

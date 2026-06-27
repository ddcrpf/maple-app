package com.finguard.data.usage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

// Proves the UsageWatcher call-site logic that FinGuardApp.checkUsageAndNotify() exercises.
// FinGuardApp wires: every 15-minute poll → UsageWatcher.check(source) → suggest notification.
class UsageWatcherLoopTest {

    private lateinit var watcher: UsageWatcher

    @Before
    fun setUp() {
        watcher = UsageWatcher(cooldownMs = 1_000L)
    }

    @Test
    fun check_returns_package_when_target_app_is_in_foreground() {
        val source = StubUsageStatsSource(
            permissionGranted = true,
            recentForegroundPackage = "in.swiggy.android"
        )
        val result = watcher.check(source, nowMs = 10_000L)
        assertEquals("in.swiggy.android", result)
    }

    @Test
    fun check_returns_null_when_non_target_app_is_in_foreground() {
        val source = StubUsageStatsSource(
            permissionGranted = true,
            recentForegroundPackage = "com.example.someotherap"
        )
        val result = watcher.check(source, nowMs = 10_000L)
        assertNull(result)
    }

    @Test
    fun check_returns_null_when_permission_not_granted() {
        val source = StubUsageStatsSource(
            permissionGranted = false,
            recentForegroundPackage = "in.swiggy.android"
        )
        val result = watcher.check(source, nowMs = 10_000L)
        assertNull(result)
    }

    @Test
    fun second_check_within_cooldown_returns_null() {
        val source = StubUsageStatsSource(permissionGranted = true, recentForegroundPackage = "app.zomato")
        watcher.check(source, nowMs = 10_000L)
        val second = watcher.check(source, nowMs = 10_500L)
        assertNull("Cooldown must suppress repeated fires", second)
    }

    @Test
    fun check_fires_again_after_cooldown_expires() {
        val source = StubUsageStatsSource(permissionGranted = true, recentForegroundPackage = "app.zomato")
        watcher.check(source, nowMs = 10_000L)
        val result = watcher.check(source, nowMs = 12_000L)
        assertEquals("app.zomato", result)
    }

    @Test
    fun all_four_target_packages_are_detected() {
        val targets = listOf("in.swiggy.android", "app.zomato", "com.amazon.mShop.android.shopping", "com.grofers.customerapp")
        var now = 0L
        for (pkg in targets) {
            val w = UsageWatcher(cooldownMs = 1L)
            val source = StubUsageStatsSource(permissionGranted = true, recentForegroundPackage = pkg)
            val result = w.check(source, nowMs = now)
            assertEquals("Package $pkg must be detected", pkg, result)
            now += 100L
        }
    }
}

private class StubUsageStatsSource(
    private val permissionGranted: Boolean,
    private val recentForegroundPackage: String?
) : UsageStatsSource {
    override fun isPermissionGranted(): Boolean = permissionGranted
    override fun getRecentForegroundPackage(lookbackMs: Long): String? = recentForegroundPackage
}

package com.finguard.data.usage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

private class FakeUsageStatsSource(
    private var permissionGranted: Boolean = true,
    private var foregroundPackage: String? = null
) : UsageStatsSource {
    override fun isPermissionGranted() = permissionGranted
    override fun getRecentForegroundPackage(lookbackMs: Long) = foregroundPackage

    fun setPackage(pkg: String?) { foregroundPackage = pkg }
    fun setPermission(granted: Boolean) { permissionGranted = granted }
}

class UsageWatcherTest {

    private lateinit var watcher: UsageWatcher
    private lateinit var source: FakeUsageStatsSource
    private val now = 1_000_000L

    @Before
    fun setUp() {
        watcher = UsageWatcher(cooldownMs = 4 * 60 * 60 * 1000L)
        source = FakeUsageStatsSource()
    }

    @Test
    fun returns_null_when_permission_not_granted() {
        source.setPermission(false)
        source.setPackage("in.swiggy.android")
        assertNull(watcher.check(source, now))
    }

    @Test
    fun returns_null_when_no_foreground_package() {
        source.setPackage(null)
        assertNull(watcher.check(source, now))
    }

    @Test
    fun returns_null_for_non_target_package() {
        source.setPackage("com.example.notes")
        assertNull(watcher.check(source, now))
    }

    @Test
    fun returns_package_for_swiggy() {
        source.setPackage("in.swiggy.android")
        assertEquals("in.swiggy.android", watcher.check(source, now))
    }

    @Test
    fun returns_package_for_zomato() {
        source.setPackage("app.zomato")
        assertEquals("app.zomato", watcher.check(source, now))
    }

    @Test
    fun returns_package_for_amazon() {
        source.setPackage("com.amazon.mShop.android.shopping")
        assertEquals("com.amazon.mShop.android.shopping", watcher.check(source, now))
    }

    @Test
    fun returns_null_within_cooldown_period() {
        source.setPackage("in.swiggy.android")
        watcher.check(source, now)
        val withinCooldown = now + (3 * 60 * 60 * 1000L) // 3 hours later, still in 4h window
        assertNull(watcher.check(source, withinCooldown))
    }

    @Test
    fun returns_package_after_cooldown_expires() {
        source.setPackage("in.swiggy.android")
        watcher.check(source, now)
        val afterCooldown = now + (5 * 60 * 60 * 1000L) // 5 hours later
        assertEquals("in.swiggy.android", watcher.check(source, afterCooldown))
    }

    @Test
    fun cooldown_is_per_package() {
        source.setPackage("in.swiggy.android")
        watcher.check(source, now)
        source.setPackage("app.zomato")
        assertEquals("app.zomato", watcher.check(source, now))
    }

    @Test
    fun default_cooldown_is_4_hours() {
        assertEquals(4L * 60L * 60L * 1000L, UsageWatcher.DEFAULT_COOLDOWN_MS)
    }
}

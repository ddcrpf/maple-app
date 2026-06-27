package com.finguard.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class NotificationPayloadBuilderTest {

    @Test
    fun salary_day_type_produces_salary_day_spec() {
        val spec = NotificationPayloadBuilder.buildSpec(mapOf("type" to "SALARY_DAY"))
        assertNotNull(spec)
        assertEquals("maple_salary_day", spec!!.channelId)
        assertEquals(2001, spec.notificationId)
    }

    @Test
    fun weekly_pulse_type_produces_weekly_pulse_spec() {
        val spec = NotificationPayloadBuilder.buildSpec(mapOf("type" to "WEEKLY_PULSE"))
        assertNotNull(spec)
        assertEquals("maple_weekly_pulse", spec!!.channelId)
        assertEquals(2002, spec.notificationId)
    }

    @Test
    fun budget_warning_type_produces_budget_warning_spec() {
        val spec = NotificationPayloadBuilder.buildSpec(mapOf("type" to "BUDGET_WARNING"))
        assertNotNull(spec)
        assertEquals("maple_budget_warning", spec!!.channelId)
        assertEquals(2003, spec.notificationId)
    }

    @Test
    fun custom_title_and_body_are_forwarded() {
        val spec = NotificationPayloadBuilder.buildSpec(
            mapOf("type" to "SALARY_DAY", "title" to "Payday!", "body" to "Congrats")
        )
        assertEquals("Payday!", spec!!.title)
        assertEquals("Congrats", spec.body)
    }

    @Test
    fun missing_title_falls_back_to_default_for_salary_day() {
        val spec = NotificationPayloadBuilder.buildSpec(mapOf("type" to "SALARY_DAY"))
        assertNotNull(spec!!.title)
        assert(spec.title.isNotBlank())
    }

    @Test
    fun missing_title_falls_back_to_default_for_weekly_pulse() {
        val spec = NotificationPayloadBuilder.buildSpec(mapOf("type" to "WEEKLY_PULSE"))
        assertNotNull(spec!!.title)
        assert(spec.title.isNotBlank())
    }

    @Test
    fun missing_title_falls_back_to_default_for_budget_warning() {
        val spec = NotificationPayloadBuilder.buildSpec(mapOf("type" to "BUDGET_WARNING"))
        assertNotNull(spec!!.title)
        assert(spec.title.isNotBlank())
    }

    @Test
    fun unknown_type_returns_null() {
        assertNull(NotificationPayloadBuilder.buildSpec(mapOf("type" to "UNKNOWN_TYPE")))
    }

    @Test
    fun empty_data_returns_null() {
        assertNull(NotificationPayloadBuilder.buildSpec(emptyMap()))
    }

    @Test
    fun each_notification_type_has_distinct_channel_id() {
        val salary = NotificationPayloadBuilder.buildSpec(mapOf("type" to "SALARY_DAY"))!!.channelId
        val pulse = NotificationPayloadBuilder.buildSpec(mapOf("type" to "WEEKLY_PULSE"))!!.channelId
        val warning = NotificationPayloadBuilder.buildSpec(mapOf("type" to "BUDGET_WARNING"))!!.channelId
        assert(salary != pulse && pulse != warning && salary != warning)
    }
}

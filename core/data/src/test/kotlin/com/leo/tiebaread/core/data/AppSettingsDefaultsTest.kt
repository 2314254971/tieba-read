package com.leo.tiebaread.core.data

import org.junit.Assert.assertFalse
import org.junit.Test

class AppSettingsDefaultsTest {
    @Test
    fun writeActionsRequireExplicitOptIn() {
        val settings = AppSettings()

        assertFalse(settings.highRiskOperationsEnabled)
        assertFalse(settings.postingEnabled)
        assertFalse(settings.replyingEnabled)
        assertFalse(settings.likingEnabled)
    }
}

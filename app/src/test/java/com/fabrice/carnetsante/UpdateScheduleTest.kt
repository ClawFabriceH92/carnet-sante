package com.fabrice.carnetsante

import com.fabrice.carnetsante.update.UpdateSchedule
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateScheduleTest {

    @Test
    fun premiere_verification_autorisee() {
        assertTrue(UpdateSchedule.isDue(manual = false, lastCheckAt = UpdateSchedule.NEVER, now = 1_000_000))
    }

    @Test
    fun pas_deux_verifications_dans_l_heure() {
        val maintenant = 10_000_000L
        assertFalse(UpdateSchedule.isDue(false, maintenant - 30_000, maintenant))
        assertTrue(UpdateSchedule.isDue(false, maintenant - UpdateSchedule.MIN_INTERVAL_MS, maintenant))
    }

    @Test
    fun verification_manuelle_toujours_autorisee() {
        val maintenant = 10_000_000L
        assertTrue(UpdateSchedule.isDue(true, maintenant - 1, maintenant))
    }
}

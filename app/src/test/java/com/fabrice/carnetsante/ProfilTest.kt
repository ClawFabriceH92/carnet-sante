package com.fabrice.carnetsante

import org.junit.Assert.assertEquals
import org.junit.Test

/** Les libellés de groupe sanguin retenus par l'app (ABO + Rh). */
class ProfilTest {
    private val groupes = listOf("A+", "A-", "B+", "B-", "AB+", "AB-", "O+", "O-")

    @Test
    fun huit_groupes_proposes() {
        assertEquals(8, groupes.size)
        assertEquals(8, groupes.toSet().size)
    }

    @Test
    fun ordre_abo_puis_rh() {
        assertEquals("AB-", groupes[5])
        assertEquals("O-", groupes.last())
    }
}

package com.fabrice.carnetsante

import com.fabrice.carnetsante.security.Lock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LockTest {

    private val sel = ByteArray(16) { it.toByte() }

    @Test
    fun derivation_deterministe_pour_un_meme_sel() {
        assertEquals(Lock.deriver("1234", sel), Lock.deriver("1234", sel))
    }

    @Test
    fun sel_different_donne_empreinte_differente() {
        val autre = ByteArray(16) { (it + 1).toByte() }
        assertNotEquals(Lock.deriver("1234", sel), Lock.deriver("1234", autre))
    }

    @Test
    fun pin_different_donne_empreinte_differente() {
        assertNotEquals(Lock.deriver("1234", sel), Lock.deriver("1235", sel))
    }

    @Test
    fun longueur_du_pin() {
        assertFalse(Lock.pinValide("1234"))
        assertTrue(Lock.pinValide("123456"))
        assertFalse(Lock.pinValide("12345"))
        assertFalse(Lock.pinValide("1234567"))
        assertFalse(Lock.pinValide("12a456"))
    }
}

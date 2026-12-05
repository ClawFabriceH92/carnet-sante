package com.fabrice.carnetsante

import com.fabrice.carnetsante.data.Imc
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ImcTest {

    @Test
    fun calcul_simple() {
        // 78 kg pour 1,80 m -> 24,1
        assertEquals(24.1, Imc.calculer(78.0, 180)!!, 0.05)
    }

    @Test
    fun categories_oms() {
        assertEquals("Insuffisance pondérale", Imc.qualifier(17.2).categorie)
        assertEquals("Corpulence normale", Imc.qualifier(22.0).categorie)
        assertEquals("Surpoids", Imc.qualifier(27.4).categorie)
        assertEquals("Obésité", Imc.qualifier(31.0).categorie)
    }

    @Test
    fun bornes_exactes() {
        // 18,5 et 25,0 sont les seuils : 18,5 est normal, 25,0 est surpoids.
        assertEquals("Corpulence normale", Imc.qualifier(18.5).categorie)
        assertEquals("Surpoids", Imc.qualifier(25.0).categorie)
        assertEquals("Obésité", Imc.qualifier(30.0).categorie)
    }

    @Test
    fun entrees_invalides() {
        assertNull(Imc.calculer(null, 180))
        assertNull(Imc.calculer(78.0, null))
        assertNull(Imc.calculer(78.0, 90))
        assertNull(Imc.calculer(0.0, 180))
    }
}

package com.hiago.forja.data

import java.nio.charset.Charset
import org.junit.Assert.assertEquals
import org.junit.Test

class TextRepairTest {
    /** Simula o defeito: texto UTF-8 lido como GBK. */
    private fun embaralha(s: String) = String(s.toByteArray(Charsets.UTF_8), Charset.forName("GBK"))

    @Test fun consertaAcentoEmbaralhado() {
        val quebrado = embaralha("Pêndulo")
        assertEquals("P锚ndulo", quebrado)
        assertEquals("Pêndulo", TextRepair.fix(quebrado))
    }

    @Test fun textoNormalVoltaIgual() {
        assertEquals("Supino reto", TextRepair.fix("Supino reto"))
        assertEquals("Elevação lateral", TextRepair.fix("Elevação lateral"))
        assertEquals("", TextRepair.fix(""))
    }
}

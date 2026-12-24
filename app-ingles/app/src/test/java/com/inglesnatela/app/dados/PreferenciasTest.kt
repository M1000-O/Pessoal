package com.inglesnatela.app.dados

import androidx.test.core.app.ApplicationProvider
import com.inglesnatela.app.nucleo.pronuncia.Sotaque
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PreferenciasTest {
    private fun abrir() = Preferencias(ApplicationProvider.getApplicationContext())

    @Test fun `comeca com valores uteis`() {
        assertEquals(Ajustes(), abrir().ajustes.value)
        assertEquals(Sotaque.AMERICANO, Ajustes().sotaque)
        assertEquals(ModoDoBotao.TELA_INTEIRA, Ajustes().modo)
    }

    @Test fun `mudanca aparece na hora e fica guardada`() {
        val p = abrir()
        p.mudar { it.copy(sotaque = Sotaque.BRITANICO, velocidade = 0.8f, nivel = "B1", modo = ModoDoBotao.PALAVRA, novasPorDia = 10, bolhaX = 0.9f, bolhaY = 0.2f, boasVindasVistas = true) }
        assertEquals(Sotaque.BRITANICO, p.ajustes.value.sotaque)
        assertEquals(p.ajustes.value, abrir().ajustes.value)
    }
}

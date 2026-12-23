package com.inglesnatela.app.nucleo.texto

import com.inglesnatela.app.nucleo.Lingua.EN
import com.inglesnatela.app.nucleo.Lingua.PT
import org.junit.Assert.assertEquals
import org.junit.Test

class NumerosTest {
    @Test fun `escreve o numero do jeito da outra lingua`() {
        val casos = mapOf("1,234" to "1.234", "1,299.99" to "1.299,99", "2.5" to "2,5", "1.2K" to "1,2 mil", "3M" to "3 mi", "20" to "20")
        for ((ingles, portugues) in casos) assertEquals(portugues, numeroPara(PT, ingles))
        assertEquals("1,299.99", numeroPara(EN, "1.299,99"))
    }

    @Test fun `hora, data e versao ficam iguais`() {
        for (n in listOf("12:45", "2.3.1", "10/12/2024", "1998", "192.168.0.1", "4G", "1,23,4")) assertEquals(n, numeroPara(PT, n))
    }

    @Test fun `conserta o numero que o tradutor escreveu misturado`() {
        assertEquals("Custa $1.299,99 mais imposto", acertarNumeros("It costs $1,299.99 plus tax", "Custa $1,299,99 mais imposto"))
        assertEquals("Tem 1.234 itens", acertarNumeros("It has 1,234 items", "Tem 1,234 itens"))
        assertEquals("Versão 2.3.1", acertarNumeros("Version 2.3.1", "Versão 2.3.1"))
        assertEquals("Às 15 horas", acertarNumeros("At 3 p.m.", "Às 15 horas"))
    }
}

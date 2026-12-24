package com.inglesnatela.app.nucleo.traducao

import com.inglesnatela.app.nucleo.traducao.AlinhadaDeTeste.montar
import org.junit.Assert.assertEquals
import org.junit.Test

class AlinhadaTest {
    private fun Alinhada.de(trecho: String) = original.indexOf(trecho).let { traducaoDe(it, it + trecho.length) }

    @Test fun `trecho com varias palavras`() {
        val a = montar("She turned down the offer", "Ela recusou a oferta", listOf(0, 1, 3, 4))
        assertEquals("recusou", a.de("turned down"))
        assertEquals("Ela", a.de("She"))
        assertEquals("a oferta", a.de("the offer"))
    }

    @Test fun `pronome grudado no verbo e palavra com hifen`() {
        val a = montar("I saw him", "Eu vi-o", listOf(0, 1, 2))
        assertEquals("vi", a.de("saw"))
        assertEquals("o", a.de("him"))
        assertEquals("guarda-chuva", montar("my umbrella", "meu guarda-chuva", listOf(0, 1, 1)).de("umbrella"))
    }

    @Test fun `pedacos separados da traducao aparecem com reticencias`() {
        assertEquals("não … mais", montar("I work there no longer", "não trabalho lá mais", listOf(3, 1, 2, 4)).de("no longer"))
    }

    @Test fun `expressao separada junta os dois trechos`() {
        val a = montar("She turned the offer down", "Ela recusou a oferta", listOf(0, 1, 2, 3))
        assertEquals("recusou", a.traducaoDe(listOf(4..9, 21..24)))
    }

    @Test fun `palavra sem par na traducao`() {
        val a = montar("Where did you go", "Onde foi", listOf(0, 3))
        assertEquals(null, a.de("did"))
        assertEquals(null, a.traducaoDe(5, 6))
    }
}

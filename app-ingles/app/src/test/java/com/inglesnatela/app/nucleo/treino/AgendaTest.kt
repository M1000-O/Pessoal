package com.inglesnatela.app.nucleo.treino

import org.junit.Assert.assertEquals
import org.junit.Test

class AgendaTest {
    private val agora = 1_800_000_000_000L
    private val novo = Salvo(id = "1", en = "load", pt = "carga", origem = "dicionario", criadoEm = agora)

    private fun depoisDe(vararg notas: Int): Salvo = notas.fold(novo) { s, nota -> agendar(s, nota, agora) }

    /** Os números foram tirados da função agendar() do painel (src/paginas/Estudo.jsx). */
    @Test fun `mesmos numeros do painel`() {
        depoisDe(5).let { assertEquals(listOf(2.6, 1, 1), listOf(it.ef, it.intervalo, it.repeticoes)) }
        depoisDe(4, 4).let { assertEquals(listOf(2.5, 6, 2), listOf(it.ef, it.intervalo, it.repeticoes)) }
        depoisDe(5, 5, 5).let { assertEquals(6 * 2.7, it.intervalo.toDouble(), 0.5); assertEquals(3, it.repeticoes) }
        depoisDe(3).let { assertEquals(2.36, it.ef, 1e-9) }
        depoisDe(4, 4, 4, 1).let { assertEquals(listOf(2.5, 1, 0), listOf(it.ef, it.intervalo, it.repeticoes)) }
        assertEquals("nunca fica abaixo de 1,3", 1.3, depoisDe(*IntArray(20) { 3 }).ef, 1e-9)
    }

    @Test fun `a proxima vez conta em dias a partir de agora`() {
        assertEquals(agora + 86_400_000L, depoisDe(1).proximo)
        assertEquals(agora + 6 * 86_400_000L, depoisDe(4, 4).proximo)
    }

    @Test fun `os quatro botoes viram notas`() {
        assertEquals(listOf(1, 3, 4, 5), Resposta.entries.map { it.nota })
        assertEquals("amanhã", quandoVolta(novo, Resposta.ERREI))
        assertEquals("em 6 dias", quandoVolta(depoisDe(4), Resposta.BOM))
        assertEquals("em 1 mês", quandoVolta(depoisDe(4, 4, 4), Resposta.BOM))
        assertEquals("em 3 meses", quandoVolta(depoisDe(4, 4, 4, 4), Resposta.FACIL))
        assertEquals("em 2 anos", quandoVolta(depoisDe(4, 4, 4, 4, 4, 4), Resposta.BOM))
    }
}

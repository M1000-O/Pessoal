package com.inglesnatela.app.nucleo.treino

import com.inglesnatela.app.nucleo.treino.TipoDeExercicio.CONHECER
import com.inglesnatela.app.nucleo.treino.TipoDeExercicio.ENTENDER
import com.inglesnatela.app.nucleo.treino.TipoDeExercicio.FALAR
import com.inglesnatela.app.nucleo.treino.TipoDeExercicio.OUVIR
import com.inglesnatela.app.nucleo.treino.TipoDeExercicio.TRADUZIR
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TreinoTest {
    private val agora = 1_800_000_000_000L
    private fun salvo(n: Int, repeticoes: Int = 0, proximo: Long = agora) =
        Salvo("$n", "word $n", "palavra $n", "tela", criadoEm = agora - 1000 + n, repeticoes = repeticoes, intervalo = repeticoes, proximo = proximo)

    @Test fun `o tipo de exercicio avanca com as repeticoes`() {
        val tipos = (0..7).map { r -> montarSessao(listOf(salvo(1, r)), emptyList(), temMicrofone = true, temVoz = true).single().tipo }
        assertEquals(listOf(ENTENDER, OUVIR, TRADUZIR, FALAR, OUVIR, TRADUZIR, FALAR, OUVIR), tipos)
    }

    @Test fun `sem microfone nao ha fala, e sem voz nao ha escuta`() {
        val salvos = List(40) { salvo(it, it % 8) }
        assertTrue(montarSessao(salvos, emptyList(), temMicrofone = false, temVoz = true, limite = 40).none { it.tipo == FALAR })
        assertTrue(montarSessao(salvos, emptyList(), temMicrofone = true, temVoz = false, limite = 40).none { it.tipo == OUVIR })
        assertEquals(setOf(ENTENDER, TRADUZIR), montarSessao(salvos, emptyList(), temMicrofone = false, temVoz = false, limite = 40).map { it.tipo }.toSet())
    }

    @Test fun `novas entram espalhadas entre as que estao vencidas`() {
        val s = montarSessao(List(9) { salvo(it, 2) }, List(3) { salvo(100 + it) }, temMicrofone = true, temVoz = true)
        assertEquals(12, s.size)
        assertEquals("começa por uma já conhecida", "0", s.first().salvo.id)
        val novas = s.indices.filter { s[it].salvo.id.toInt() >= 100 }
        assertTrue(novas.toString(), novas.zipWithNext().all { (a, b) -> b - a >= 3 })
        assertTrue(novas.all { s[it].tipo == CONHECER })
    }

    @Test fun `a sessao tem tamanho maximo e as mais atrasadas entram primeiro`() {
        val s = montarSessao(List(50) { salvo(it, 2, proximo = agora - it) }, List(5) { salvo(100 + it) }, temMicrofone = true, temVoz = true, limite = 20)
        assertEquals(20, s.size)
        assertTrue(s.any { it.salvo.id == "49" })
        assertFalse(s.any { it.salvo.id == "0" })
    }

    @Test fun `quem errou volta no fim, uma vez so por erro`() {
        val t = Treino(List(3) { Exercicio(ENTENDER, salvo(it)) })
        assertEquals("0", t.atual?.salvo?.id)
        val errado = t.responder(Resposta.ERREI, agora)
        assertEquals(1, errado.intervalo)
        t.responder(Resposta.BOM, agora)
        t.responder(Resposta.FACIL, agora)
        assertEquals("0", t.atual?.salvo?.id)
        assertEquals("na volta não muda a agenda de novo", errado, t.responder(Resposta.BOM, agora))
        assertEquals(null, t.atual)
        assertEquals(Resumo(feitos = 3, acertos = 2), t.resumo)
    }

    @Test fun `palavra nova e apresentada antes de ser cobrada`() {
        val t = Treino(listOf(Exercicio(CONHECER, salvo(1)), Exercicio(CONHECER, salvo(2)), Exercicio(OUVIR, salvo(3, 1))))
        t.conhecer(aprender = true)
        t.conhecer(aprender = false)
        t.responder(Resposta.BOM, agora)
        assertEquals("volta para ser lembrada", ENTENDER to "1", t.atual?.let { it.tipo to it.salvo.id })
        assertEquals(1, t.responder(Resposta.BOM, agora).repeticoes)
        assertEquals("a que já era conhecida não conta", Resumo(feitos = 2, acertos = 2), t.resumo)
        assertEquals(1f, t.andamento)
    }

    @Test fun `andamento vai de zero a um`() {
        val t = Treino(List(4) { Exercicio(ENTENDER, salvo(it)) })
        assertEquals(0f, t.andamento)
        repeat(2) { t.responder(Resposta.BOM, agora) }
        assertEquals(0.5f, t.andamento)
        repeat(2) { t.responder(Resposta.BOM, agora) }
        assertEquals(1f, t.andamento)
    }

    @Test fun `treino vazio ja comeca terminado`() {
        val t = Treino(emptyList())
        assertEquals(null, t.atual)
        assertEquals(Resumo(0, 0), t.resumo)
    }

    @Test fun `dias seguidos`() {
        assertEquals(0, diasSeguidos(emptySet(), hoje = 100L))
        assertEquals(3, diasSeguidos(setOf(98L, 99L, 100L), hoje = 100L))
        assertEquals("hoje ainda dá tempo", 2, diasSeguidos(setOf(98L, 99L), hoje = 100L))
        assertEquals(0, diasSeguidos(setOf(97L, 98L), hoje = 100L))
        assertEquals(1, diasSeguidos(setOf(97L, 98L, 100L), hoje = 100L))
    }
}

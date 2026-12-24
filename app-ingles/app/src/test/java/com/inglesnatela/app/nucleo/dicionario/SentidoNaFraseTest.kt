package com.inglesnatela.app.nucleo.dicionario

import com.inglesnatela.app.nucleo.Lingua
import com.inglesnatela.app.nucleo.Lingua.EN
import com.inglesnatela.app.nucleo.Lingua.PT
import com.inglesnatela.app.nucleo.traducao.Alinhada
import com.inglesnatela.app.nucleo.traducao.AlinhadaDeTeste.montar
import com.inglesnatela.app.nucleo.traducao.Camadas
import com.inglesnatela.app.nucleo.traducao.ListasDeTeste
import com.inglesnatela.app.nucleo.traducao.Motor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SentidoNaFraseTest {
    /** Um motor que já sabe a ligação de cada frase dos testes. */
    private class Pronto(vararg val frases: Alinhada) : Motor {
        var pedidos = 0
        override fun traduzir(textos: List<String>, de: Lingua) = textos.map { t -> frases.first { it.original == t }.traducao }
        override fun alinhar(frase: String, de: Lingua) = frases.firstOrNull { it.original == frase }.also { pedidos++ }
    }

    private val motor = Pronto(
        montar("I saw him yesterday.", "Eu vi-o ontem.", listOf(0, 1, 2, 3)),
        montar("Turn right at the corner.", "Vire à direita na esquina.", listOf(0, 1, 1, 2, 4)),
        montar("You are right.", "Você está certo.", listOf(0, 1, 2)),
        montar("This box is very light.", "Esta caixa é muito leve.", listOf(0, 1, 2, 3, 4)),
        montar("She turned down the offer.", "Ela recusou a oferta.", listOf(0, 1, 3, 4)),
        montar("She turned the offer down.", "Ela recusou a oferta.", listOf(0, 1, 2, 3)),
        montar("He turned down the road.", "Ele virou na estrada.", listOf(0, 1, 2, 4)),
        montar("The apple is on the truck.", "A maçã está no camião.", listOf(0, 1, 2, 3, 5)),
        montar("The driver is late.", "O motorista está atrasado.", listOf(0, 1, 2, 3)),
        montar("Don't give up!", "Não desista!", listOf(0, 1)),
        montar("Ele foi ontem.", "He went yesterday.", listOf(0, 1, 2)),
    )
    private val sentido = SentidoNaFrase(DicionarioDeTeste.dicionario, camadas, motor)

    private fun tocar(frase: String, palavra: String, de: Lingua = EN) = sentido.daPalavra(frase, frase.indexOf(palavra) + 1, de)!!

    @Test fun `o significado e o que combina com a frase`() {
        val saw = tocar("I saw him yesterday.", "saw")
        assertEquals("ver", saw.significado)
        assertEquals("vi", saw.naFrase)
        assertEquals("see", saw.verbetes.first().palavra)
        assertEquals("direita", tocar("Turn right at the corner.", "right").significado)
        assertEquals("certo", tocar("You are right.", "right").significado)
        assertEquals("leve", tocar("This box is very light.", "light").significado)
        assertEquals("ir", sentido.daPalavra("Ele foi ontem.", 5, PT)!!.verbetes.first().palavra)
        assertEquals("go", tocar("Ele foi ontem.", "foi", PT).significado)
    }

    @Test fun `tocar em qualquer parte da expressao mostra a expressao`() {
        for (parte in listOf("turned", "down")) for (frase in listOf("She turned down the offer.", "She turned the offer down.")) {
            val e = tocar(frase, parte).expressao!!
            assertEquals("$parte em $frase", "turn down" to "recusar", e.nome to e.sentido)
            assertEquals("turn down", e.verbete?.palavra)
        }
        assertNull("o que está no meio não é a expressão", tocar("She turned the offer down.", "offer").expressao)
        assertEquals("give up" to "desistir", tocar("Don't give up!", "up").expressao!!.let { it.nome to it.sentido })
    }

    @Test fun `palavras usadas ao pe da letra nao viram expressao`() {
        val t = tocar("He turned down the road.", "turned")
        assertNull(t.expressao)
        assertEquals("virar", t.significado)
    }

    @Test fun `palavra fora do dicionario usa a traducao da frase, em portugues do Brasil`() {
        val t = tocar("The apple is on the truck.", "truck")
        assertEquals("caminhão", t.significado)
        assertEquals(emptyList<Verbete>(), t.verbetes)
    }

    @Test fun `sem o tradutor vale o primeiro significado do dicionario`() {
        val t = tocar("Some light rain", "light")
        assertEquals("luz", t.significado)
        assertNull(t.naFrase)
    }

    @Test fun `expressao da lista curada traz o exemplo`() {
        val e = tocar("It was raining cats and dogs.", "cats").expressao!!
        assertEquals("rain cats and dogs", e.nome)
        assertEquals(true, e.exemplo!!.contains("cats and dogs"))
    }

    @Test fun `so a frase tocada vai para o tradutor`() {
        val texto = "The driver is late. I saw him yesterday. You are right."
        assertEquals("ver", tocar(texto, "saw").significado)
        assertEquals("motorista", tocar(texto, "driver").significado)
        assertEquals(2, motor.pedidos)
    }

    @Test fun `toque fora de palavra nao abre nada`() {
        assertNull(sentido.daPalavra("I saw him... 12", 10, EN))
        assertNull(sentido.daPalavra("I saw him", 40, EN))
        assertNull(sentido.daPalavra("", 0, EN))
        assertEquals("him", sentido.daPalavra("I saw him", 9, EN)!!.palavra)
    }

    @Test fun `palavra por palavra junta a expressao num pedaco so`() {
        val p = sentido.palavraPorPalavra("She turned down the offer.", EN)
        assertEquals(listOf("She", "turned down", "the", "offer"), p.map { it.texto })
        assertEquals(listOf("ela", "recusar", "a", "oferta"), p.map { it.significado })
        assertEquals(listOf(null, "turn down", null, null), p.map { it.expressao })
        assertEquals(listOf("She", "turned … down", "the", "offer"), sentido.palavraPorPalavra("She turned the offer down.", EN).map { it.texto })
    }

    @Test fun `palavra por palavra deixa nomes numeros e sinais de fora`() {
        assertEquals(listOf("I", "saw", "him", "yesterday"), sentido.palavraPorPalavra("I saw him yesterday.", EN).map { it.texto })
        assertEquals(emptyList<Pedaco>(), sentido.palavraPorPalavra("2026 — 10:30", EN))
    }

    private companion object {
        val camadas = Camadas(ListasDeTeste::ler)
    }
}

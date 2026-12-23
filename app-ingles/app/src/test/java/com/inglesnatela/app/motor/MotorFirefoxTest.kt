package com.inglesnatela.app.motor

import com.inglesnatela.app.nucleo.Lingua
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class MotorFirefoxTest {
    private lateinit var motor: MotorFirefox

    @Before fun preparar() { motor = MotorDeTeste.exigir() }

    @Test fun `traduz do ingles para o portugues`() {
        assertEquals(listOf("O caminhão quebrou na rodovia."), motor.traduzir(listOf("The truck broke down on the highway."), Lingua.EN))
    }

    @Test fun `traduz do portugues para o ingles`() {
        assertEquals(listOf("What time does the game start?"), motor.traduzir(listOf("Que horas começa o jogo?"), Lingua.PT))
    }

    @Test fun `devolve uma traducao para cada texto e na mesma ordem`() {
        val textos = (101..140).map { "I bought $it apples at the market yesterday." }
        val saida = motor.traduzir(textos, Lingua.EN)
        assertEquals(40, saida.size)
        saida.forEachIndexed { i, s -> assertTrue("posição $i: $s", Regex("\\b${i + 101}\\b").containsMatchIn(s)) }
    }

    @Test fun `emoji atravessa a ponte inteiro`() {
        assertTrue("😀" in motor.traduzir(listOf("Good morning 😀"), Lingua.EN).single())
    }

    @Test fun `texto vazio volta vazio e nao derruba os outros`() {
        assertEquals("", motor.traduzir(listOf("", "Good morning."), Lingua.EN).first())
    }

    @Test fun `lista vazia volta vazia`() {
        assertEquals(emptyList<String>(), motor.traduzir(emptyList(), Lingua.EN))
    }

    @Test fun `recusa lingua que nao conhece`() {
        assertThrows(IllegalArgumentException::class.java) { motor.traduzir(listOf("hola"), Lingua.OUTRA) }
    }

    /** Com a lista de palavras candidatas do Firefox, saía "Não apandei o teu nome" e "Troucei". */
    @Test
    fun `nao inventa palavras`() {
        val saida = motor.traduzir(listOf("I didn't catch your name.", "I brought my camera along.", "The doctor treated my broken leg."), Lingua.EN)
        assertTrue(saida.toString(), "Trouxe" in saida[1] && "tratou" in saida[2])
        assertTrue(saida.toString(), "apandei" !in saida[0])
    }
}

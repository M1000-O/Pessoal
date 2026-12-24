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

    @Test fun `dois motores abertos ao mesmo tempo nao se atrapalham`() {
        MotorDeTeste.novo().use { outro ->
            assertEquals(listOf("Bom dia."), outro.traduzir(listOf("Good morning."), Lingua.EN))
        }
        assertEquals(listOf("Bom dia."), motor.traduzir(listOf("Good morning."), Lingua.EN))
    }

    @Test fun `depois de fechado abre de novo sozinho`() {
        MotorDeTeste.novo().use { outro ->
            outro.traduzir(listOf("Good morning."), Lingua.EN)
            outro.close()
            assertEquals(listOf("Bom dia."), outro.traduzir(listOf("Good morning."), Lingua.EN))
        }
    }

    /** Que palavras da tradução vieram de [palavra]. */
    private fun ligadas(frase: String, palavra: String, de: Lingua = Lingua.EN): String {
        val a = motor.alinhar(frase, de)!!
        val i = frase.indexOf(palavra)
        return a.traducaoDe(i, i + palavra.length).orEmpty()
    }

    @Test fun `diz de que palavra veio cada parte da traducao`() {
        assertEquals("O caminhão quebrou na rodovia.", motor.alinhar("The truck broke down on the highway.", Lingua.EN)!!.traducao)
        assertEquals("caminhão", ligadas("The truck broke down on the highway.", "truck"))
        assertEquals("quebrou", ligadas("The truck broke down on the highway.", "broke down"))
        assertEquals("rodovia", ligadas("The truck broke down on the highway.", "highway"))
        assertEquals("direita", ligadas("Turn right at the corner.", "right"))
        assertEquals("vi", ligadas("I saw him yesterday.", "saw"))
        assertEquals("o", ligadas("I saw him yesterday.", "him"))
        assertEquals("maçãs", ligadas("Yesterday I bought ten apples 😀 at the market.", "apples"))
        assertEquals("game", ligadas("Que horas começa o jogo?", "jogo", Lingua.PT))
    }

    @Test fun `alinhar texto vazio ou de varias linhas nao quebra`() {
        assertEquals(null, motor.alinhar("", Lingua.EN))
        assertEquals("motorista", ligadas("The driver\nis late.", "driver"))
    }

    /** Com a lista de palavras candidatas do Firefox, saía "Não apandei o teu nome" e "Troucei". */
    @Test
    fun `nao inventa palavras`() {
        val saida = motor.traduzir(listOf("I didn't catch your name.", "I brought my camera along.", "The doctor treated my broken leg."), Lingua.EN)
        assertTrue(saida.toString(), "Trouxe" in saida[1] && "tratou" in saida[2])
        assertTrue(saida.toString(), "apandei" !in saida[0])
    }
}

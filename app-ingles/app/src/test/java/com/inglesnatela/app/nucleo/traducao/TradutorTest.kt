package com.inglesnatela.app.nucleo.traducao

import com.inglesnatela.app.motor.MotorDeTeste
import com.inglesnatela.app.nucleo.Lingua
import com.inglesnatela.app.nucleo.Lingua.EN
import com.inglesnatela.app.nucleo.Lingua.PT
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class TradutorTest {
    private lateinit var tradutor: Tradutor

    @Before fun preparar() { tradutor = Tradutor(MotorDeTeste.exigir(), camadas) }

    private fun pt(texto: String) = tradutor.traduzir(listOf(texto), EN).single()
    private fun en(texto: String) = tradutor.traduzir(listOf(texto), PT).single()

    @Test fun `expressao sai pelo sentido e fica explicada`() {
        val t = pt("It's raining cats and dogs.")
        assertTrue(t.traduzido, "chovendo" in t.traduzido && "gatos" !in t.traduzido)
        assertEquals("rain cats and dogs", t.expressoes.single().nome)
        assertFalse("literal" in pt("He let the cat out of the bag.").traduzido || "gato" in pt("He let the cat out of the bag.").traduzido)
    }

    @Test fun `botao e frase pronta nao passam pelo motor`() {
        assertEquals("Curtir" to Origem.GLOSSARIO, pt("Like").let { it.traduzido to it.origem })
        assertEquals("Como você está?" to Origem.FRASE_PRONTA, pt("How are you?").let { it.traduzido to it.origem })
        assertEquals("Like", en("Curtir").traduzido)
    }

    @Test fun `escrita de internet`() {
        val t = pt("idk what ur talking about lol").traduzido
        assertTrue(t, "idk" !in t && t.endsWith("kkk") && "não sei" in t.lowercase())
        assertTrue("today" in en("vc vai vir hj?").traduzido)
        assertEquals("kkkkk", pt("lmao").traduzido)
    }

    @Test fun `sai em portugues do Brasil`() {
        val t = pt("Can you give me a hand with this?").traduzido
        assertTrue(t, "-me" !in t && "ajudar" in t)
        val favor = en("Você pode me quebrar um galho?").traduzido
        assertTrue(favor, "favor" in favor || "help" in favor)
    }

    @Test fun `link, pessoa, assunto e emoji saem iguais`() {
        for (texto in listOf(
            "Check out https://example.com/a?b=1 for more info 😀", "Thanks @john_doe for the help with #android today!", "I love this 😍 so much ❤️", "Email me at ana@site.com.",
            "@maria @joao look at this", "Read more: www.site.org/en/news",
        )) {
            val t = pt(texto).traduzido
            for (p in listOf("https://example.com/a?b=1", "😀", "@john_doe", "#android", "😍", "❤️", "ana@site.com", "@maria", "@joao", "www.site.org/en/news"))
                if (p in texto) assertTrue("$texto -> $t", p in t)
        }
    }

    @Test fun `o que nao tem palavra ou e nome volta igual`() {
        for (texto in listOf("12:45", "😀😀", "WhatsApp", "", "   ", "@joao", "$ 20.00", "https://site.com")) {
            assertEquals(texto to Origem.IGUAL, pt(texto).let { it.traduzido to it.origem })
        }
    }

    @Test fun `sinal e emoji das pontas voltam no lugar`() {
        assertEquals("▶ Reproduzir", pt("▶ Play").traduzido)
        assertEquals("• Compartilhar", pt("• Share").traduzido)
        assertEquals("\"Curtir\"", pt("\"Like\"").traduzido)
        assertEquals("Curtir 👍", pt("Like 👍").traduzido)
    }

    @Test fun `varias frases mantem os espacos e as linhas`() {
        val t = pt("Good morning!\n\nThe truck broke down on the highway.  Mr. Smith is waiting.")
        assertEquals("Bom dia!\n\nO caminhão quebrou na rodovia.  O Sr. Smith está esperando.", t.traduzido)
    }

    @Test fun `caixa alta continua caixa alta`() {
        val t = pt("SETTINGS AND PRIVACY").traduzido
        assertEquals(t.uppercase(), t)
    }

    @Test fun `comeco de frase sai com maiuscula`() {
        val motor = object : Motor { override fun traduzir(textos: List<String>, de: Lingua) = textos.map { "transportam mercadorias." } }
        assertEquals("Transportam mercadorias.", Tradutor(motor, camadas).traduzir(listOf("They haul goods."), EN).single().traduzido)
        assertEquals("transportam mercadorias.", Tradutor(motor, camadas).traduzir(listOf("they haul goods."), EN).single().traduzido)
    }

    @Test fun `numero grande sai no formato certo`() {
        assertTrue("1.299,99" in pt("It costs $1,299.99 plus tax.").traduzido)
    }

    @Test fun `palavra solta vem do dicionario, com as outras traducoes`() {
        val dicionario = object : FrasesProntas {
            override fun procurar(texto: String, de: Lingua) = if (texto.equals("borrow", true)) listOf("pegar emprestado", "tomar emprestado") else emptyList()
        }
        val t = Tradutor(MotorDeTeste.exigir(), camadas, dicionario).traduzir(listOf("Borrow"), EN).single()
        assertEquals("Pegar emprestado" to Origem.DICIONARIO, t.traduzido to t.origem)
        assertEquals(listOf("tomar emprestado"), t.outras)
    }

    @Test fun `tela cheia chega em partes e na ordem`() {
        val textos = List(300) { "I bought ${it + 100} apples at the market." }
        val chegaram = ArrayList<Pair<Int, Traducao>>()
        tradutor.emPartes(textos, EN, parte = 25) { i, t -> chegaram += i to t }
        assertEquals(textos.indices.toList(), chegaram.map { it.first })
        for ((i, t) in chegaram) assertTrue(t.traduzido, "${i + 100}" in t.traduzido)
    }

    @Test fun `texto longo sai de cima para baixo com as linhas no lugar`() {
        val linha = "The driver is tired. The truck is on the road. The road is very long. "
        val texto = "  The load is late.\n\n" + linha.repeat(24).trim() + "\n- The end\n"
        val avancos = ArrayList<String>()
        val t = tradutor.inteiro(texto, EN) { avancos += it.traduzido }
        assertEquals(texto, t.original)
        assertTrue(t.traduzido, t.traduzido.startsWith("  A carga está atrasada.\n\nO motorista está cansado.") && t.traduzido.endsWith("\n- O fim\n"))
        assertEquals(24, Regex("estrada é muito longa").findAll(t.traduzido).count())
        assertTrue("vai aparecendo aos poucos", avancos.size > 1 && avancos.zipWithNext().all { (a, b) -> b.startsWith(a.trimEnd()) })
    }

    @Test fun `texto curto continua usando as frases prontas`() {
        assertEquals("Como você está?" to Origem.FRASE_PRONTA, tradutor.inteiro("How are you?", EN).let { it.traduzido to it.origem })
    }

    @Test fun `texto repetido nao e traduzido de novo`() {
        var chamadas = 0
        val contador = object : Motor {
            override fun traduzir(textos: List<String>, de: Lingua): List<String> { chamadas += textos.size; return textos.map { "x $it" } }
        }
        val t = Tradutor(contador, camadas)
        t.traduzir(listOf("Rhinos are big animals.", "Rhinos are big animals."), EN)
        t.traduzir(listOf("Rhinos are big animals."), EN)
        assertEquals(1, chamadas)
    }

    private companion object {
        val camadas by lazy { Camadas(ListasDeTeste::ler) }
    }
}

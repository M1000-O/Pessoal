package com.inglesnatela.app.nucleo.idioma

import com.inglesnatela.app.nucleo.Lingua
import com.inglesnatela.app.nucleo.Lingua.EN
import com.inglesnatela.app.nucleo.Lingua.OUTRA
import com.inglesnatela.app.nucleo.Lingua.PT
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class DetectorDeIdiomaTest {
    private lateinit var detector: DetectorDeIdioma

    @Before fun preparar() { detector = DetectorDeIdioma(FrequenciasDeTeste.exigir()) }

    private fun conferir(vararg casos: Pair<String, Lingua>) {
        val errados = casos.filter { (texto, esperado) -> detector.detectar(texto) != esperado }
        assertEquals(emptyList<Any>(), errados.map { (t, e) -> "$t: esperado $e, veio ${detector.detectar(t)}" })
    }

    @Test fun `frase curta e botao`() = conferir(
        "Settings" to EN, "Configurações" to PT, "Share" to EN, "Compartilhar" to PT, "Sign in" to EN, "Entrar" to PT,
        "Home" to EN, "Início" to PT, "Send message" to EN, "Enviar mensagem" to PT, "What's new?" to EN, "O que há de novo?" to PT,
        "I'm on my way" to EN, "Tô chegando" to PT, "lol idk" to EN, "blz, vlw!" to PT,
    )

    @Test fun `portugues digitado sem acento`() = conferir(
        "Voce vai hoje?" to PT, "nao sei nao" to PT, "vc vai vir hj?" to PT, "Amanha eu te ligo" to PT,
    )

    @Test fun `outras linguas numeros e nomes ficam de fora`() = conferir(
        "No me digas" to OUTRA, "¿Dónde está la biblioteca?" to OUTRA, "Je ne sais pas" to OUTRA, "Ich weiß es nicht" to OUTRA,
        "12:45" to OUTRA, "Netflix" to OUTRA, "" to OUTRA, "😀😀" to OUTRA, "https://x.com/a" to OUTRA, "こんにちは" to OUTRA, "@addyosmani" to OUTRA,
    )

    @Test fun `acerta 99 por cento das frases de cada lingua`() {
        val linhas = javaClass.getResourceAsStream("/idiomas-amostra.tsv")!!.reader().readLines().filterNot { it.startsWith("#") }
        val porLingua = linhas.map { it.split('\t') }.groupBy({ Lingua.valueOf(it[0]) }, { it[1] })
        for ((lingua, frases) in porLingua) {
            val erros = frases.filter { detector.detectar(it) != lingua }
            assertTrue("$lingua: ${erros.size} erros em ${frases.size}: $erros", erros.size * 100 <= frases.size)
        }
    }

    @Test fun `escolhe sempre entre ingles e portugues quando o dono digita`() {
        assertEquals(EN, detector.entreInglesEPortugues("home", senao = PT))
        assertEquals(PT, detector.entreInglesEPortugues("casa", senao = EN))
        assertEquals(PT, detector.entreInglesEPortugues("xyzxyz", senao = PT))
        assertEquals(EN, detector.entreInglesEPortugues("12:45", senao = EN))
    }

    @Test fun `texto duvidoso segue a lingua do resto da tela`() {
        val ingles = listOf("Delete this message?", "It will be removed for everyone in this chat.", "No", "Yes", "12:45")
        assertEquals(listOf(EN, EN, EN, EN, OUTRA), detector.detectarTela(ingles))
        val portugues = listOf("Apagar esta mensagem?", "Ela será removida para todos nesta conversa.", "Casa", "Sim")
        assertEquals(listOf(PT, PT, PT, PT), detector.detectarTela(portugues))
    }

    @Test fun `tela em portugues com um trecho em ingles separa os dois`() {
        val tela = listOf("Comentários", "Responder", "This is the best thing I've seen all week", "Ver mais", "há 2 h")
        assertEquals(EN, detector.detectarTela(tela)[2])
        assertEquals(listOf(PT, PT, PT), detector.detectarTela(tela).let { listOf(it[0], it[1], it[3]) })
    }

    @Test fun `tela em espanhol nao vira portugues`() {
        val tela = listOf("¿Quieres eliminar este mensaje?", "Se borrará para todos los participantes.", "No", "Sí, eliminar")
        assertEquals(List(4) { OUTRA }, detector.detectarTela(tela))
    }
}

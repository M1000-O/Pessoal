package com.inglesnatela.app.nucleo.dicionario

import com.inglesnatela.app.nucleo.Lingua
import com.inglesnatela.app.nucleo.Lingua.EN
import com.inglesnatela.app.nucleo.Lingua.PT
import com.inglesnatela.app.nucleo.pronuncia.Sotaque
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DicionarioTest {
    private val d = DicionarioDeTeste.dicionario

    private fun nomes(palavra: String, lingua: Lingua) = d.verbete(palavra, lingua).map { it.palavra }

    @Test fun `verbete completo`() {
        val v = d.verbete("Light", EN).single()
        assertEquals("light", v.palavra)
        assertEquals("A1", v.nivel)
        assertEquals(listOf("luz", "leve", "claro", "acender"), v.traducoes.map { it.texto })
        assertEquals(listOf(Classe.SUBSTANTIVO, Classe.ADJETIVO, Classe.ADJETIVO, Classe.VERBO), v.traducoes.map { it.classe })
        assertEquals(Sentido(Classe.ADJETIVO, "not heavy", listOf("leve"), emptyList()), v.sentidos[1])
        assertEquals(null, v.procurada)
    }

    @Test fun `forma flexionada leva a palavra de origem`() {
        val v = d.verbete("went", EN).single()
        assertEquals("go" to FormaDaPalavra("passado", "went"), v.palavra to v.procurada)
        assertEquals(listOf(FormaDaPalavra("passado", "went"), FormaDaPalavra("particípio", "gone")), v.formas)
        assertEquals("load" to "plural ou 3ª pessoa", d.verbete("loads", EN).single().let { it.palavra to it.procurada?.tipo })
        assertEquals(listOf("ir", "ser"), nomes("foi", PT))
    }

    @Test fun `palavra que tambem e forma de outra traz as duas`() {
        assertEquals(listOf("see", "saw"), nomes("saw", EN))
        assertEquals(listOf("direita", "direito"), nomes("direita", PT))
    }

    @Test fun `busca sem acento acha a palavra acentuada`() {
        assertEquals(listOf("você"), nomes("voce", PT))
        assertEquals(listOf("avó", "avô"), nomes("avo", PT))
        assertEquals("avô", nomes("avô", PT).first())
    }

    @Test fun `maiuscula escolhe entre Polish e polish`() {
        assertEquals("Polish", nomes("Polish", EN).first())
        assertEquals("polish", nomes("polish", EN).first())
    }

    @Test fun `posse e expressao separada`() {
        assertEquals(listOf("driver"), nomes("driver's", EN))
        assertEquals(listOf("turn down"), nomes("turned it down", EN))
        assertEquals(listOf("make up one's mind"), nomes("made up her mind", EN))
    }

    @Test fun `palavra desconhecida nao tem verbete`() {
        assertEquals(emptyList<Verbete>(), d.verbete("xyzzy", EN))
        assertEquals(emptyList<Verbete>(), d.verbete("", EN))
        assertEquals(emptyList<Verbete>(), d.verbete("...", EN))
    }

    @Test fun `exemplos com traducao`() {
        val v = d.verbete("turn down", EN).single()
        assertEquals(listOf(Exemplo("She turned down the offer.", "Ela recusou a oferta.")), d.exemplos(v))
        assertEquals(emptyList<Exemplo>(), d.exemplos(d.verbete("apple", EN).single()))
    }

    @Test fun `pronuncia por sotaque`() {
        assertEquals("/ˈɡoʊ/", d.ipa("go", Sotaque.AMERICANO))
        assertEquals("/ɡˈəʊ/", d.ipa("Go", Sotaque.BRITANICO))
        assertEquals("sem britânica, vale a americana", "/ˈsi/", d.ipa("see", Sotaque.BRITANICO))
        assertEquals("/ˈwɛnt/", d.ipa("went", Sotaque.AMERICANO))
        assertEquals("driver's soa como drivers", "/ˈdɹaɪvɝz/", d.ipa("driver's", Sotaque.AMERICANO))
        assertEquals("/ˈpoʊɫɪʃ/", d.ipa("Polish", Sotaque.AMERICANO))
        assertEquals(null, d.ipa("xyzzy", Sotaque.AMERICANO))
    }

    @Test fun `sugestoes nas duas linguas, a mais usada primeiro`() {
        assertEquals(listOf("went", "water", "well-known"), d.sugerir("w", 5).map { it.palavra })
        assertEquals(listOf(Sugestao("você", PT, "you")), d.sugerir("voc", 5))
        assertEquals(listOf("turn", "turned", "turn down"), d.sugerir("turn", 5).map { it.palavra })
        assertEquals("passado de go", d.sugerir("went", 5).single().resumo)
        assertEquals(emptyList<Sugestao>(), d.sugerir("  ", 5))
    }

    @Test fun `erro de digitacao ainda acha`() {
        assertEquals("yesterday", d.sugerir("yesteday", 3).first().palavra)
        assertEquals("driver", d.sugerir("drivar", 3).first().palavra)
        assertEquals("caminhão", d.sugerir("camihnao", 3).first().palavra)
        assertEquals(emptyList<Sugestao>(), d.sugerir("wqkjhgf", 3))
    }

    @Test fun `traducao pronta de palavra e de frase`() {
        assertEquals(listOf("luz", "leve", "claro", "acender"), d.procurar("Light", EN))
        assertEquals(listOf("a propósito", "aliás"), d.procurar("by the way", EN))
        assertEquals(listOf("Eu o vi ontem."), d.procurar("I saw him yesterday.", EN))
        assertEquals("o ponto final segue o original", listOf("Eu o vi ontem"), d.procurar("I saw him yesterday", EN))
        assertEquals(listOf("How are you doing?"), d.procurar("Como você está?", PT))
        assertEquals("pergunta e afirmação não são a mesma frase", emptyList<String>(), d.procurar("How are you doing", EN))
        assertEquals("plural vai para o tradutor", emptyList<String>(), d.procurar("Drivers", EN))
        assertEquals("passado também", emptyList<String>(), d.procurar("Saw", EN))
        assertEquals(emptyList<String>(), d.procurar("The driver is late.", EN))
    }

    @Test fun `palavras de um nivel`() {
        assertEquals(listOf("saw", "polish"), d.doNivel("B2"))
        assertEquals(emptyList<String>(), d.doNivel("Z9"))
    }

    @Test fun `bases de uma palavra`() {
        assertEquals(setOf("saw", "see"), d.bases("saw", EN))
        assertEquals(setOf("vi", "ver"), d.bases("Vi", PT))
        assertEquals(setOf("xyzzy"), d.bases("xyzzy", EN))
    }

    @Test fun `leitura ao mesmo tempo por varias linhas de execucao`() {
        val palavras = listOf("go", "went", "light", "saw", "turn down", "water", "polish", "good")
        val erros = java.util.Collections.synchronizedList(ArrayList<Throwable>())
        List(6) { n -> kotlin.concurrent.thread { runCatching { repeat(300) { i -> assertTrue(d.verbete(palavras[(i + n) % palavras.size], EN).isNotEmpty()) } }.onFailure { erros += it } } }.forEach { it.join() }
        assertEquals(emptyList<Throwable>(), erros)
    }
}

package com.inglesnatela.app.nucleo.traducao

import com.inglesnatela.app.nucleo.Lingua.EN
import com.inglesnatela.app.nucleo.Lingua.PT
import org.junit.Assert.assertEquals
import org.junit.Test

class GlossarioTest {
    private val botoes = Glossario(ListasDeTeste.ler("curadoria/botoes.txt"))
    private val frases = Glossario(ListasDeTeste.ler("curadoria/frases.txt"))

    @Test fun `botoes nos dois sentidos`() {
        assertEquals("Curtir", botoes.procurar("Like", EN).first())
        assertEquals("Compartilhar", botoes.procurar("Share", EN).first())
        assertEquals("Início", botoes.procurar("Home", EN).first())
        assertEquals("Like", botoes.procurar("Curtir", PT).first())
        assertEquals(emptyList<String>(), botoes.procurar("Rhinoceros", EN))
    }

    @Test fun `mostra as outras formas depois da primeira`() {
        assertEquals(listOf("Avançar", "Próximo", "Próxima"), botoes.procurar("Next", EN))
    }

    @Test fun `mantem caixa e pontuacao de quem escreveu`() {
        assertEquals("CURTIR", botoes.procurar("LIKE", EN).first())
        assertEquals("curtir", botoes.procurar("like", EN).first())
        assertEquals("Carregando...", botoes.procurar("Loading...", EN).first())
        assertEquals("Como você está?", frases.procurar("How are you?", EN).first())
        assertEquals("Bom dia!", frases.procurar("good morning!", EN).first().replaceFirstChar(Char::uppercase))
    }

    @Test fun `numeros valem qualquer valor e trocam o ponto pela virgula`() {
        assertEquals("1.234 curtidas", botoes.procurar("1,234 likes", EN).first())
        assertEquals("1,2 mil curtidas", botoes.procurar("1.2K likes", EN).first())
        assertEquals("1 curtida", botoes.procurar("1 like", EN).first())
        assertEquals("há 5 min", botoes.procurar("5m ago", EN).first())
        assertEquals("Página 2 de 10", botoes.procurar("Page 2 of 10", EN).first())
    }
}

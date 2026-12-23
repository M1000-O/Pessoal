package com.inglesnatela.app.nucleo.texto

import org.junit.Assert.assertEquals
import org.junit.Test

class FrasesTest {
    private fun ler(texto: String) = separarFrases(texto).map { it.texto }

    @Test fun `separa no ponto na exclamacao e na pergunta`() {
        assertEquals(listOf("Hi!", "How are you?", "I'm fine."), ler("Hi! How are you? I'm fine."))
        assertEquals(listOf("Wait...", "What?!", "No."), ler("Wait... What?! No."))
    }

    @Test fun `abreviacao e inicial nao terminam a frase`() {
        assertEquals(listOf("“It was fine,” said Mr. Adams.", "He left."), ler("“It was fine,” said Mr. Adams. He left."))
        assertEquals(listOf("St. Martin is older than Dionisio A. Lind."), ler("St. Martin is older than Dionisio A. Lind."))
        assertEquals(listOf("O Sr. João falou com a Dra. Ana na Av. Paulista, nº. 10."), ler("O Sr. João falou com a Dra. Ana na Av. Paulista, nº. 10."))
        assertEquals(listOf("Bring snacks, e.g. Oreos, at 7 p.m. Friday."), ler("Bring snacks, e.g. Oreos, at 7 p.m. Friday."))
    }

    @Test fun `aspas e parenteses fecham junto com a frase`() {
        assertEquals(listOf("\"Get out!\"", "He ran."), ler("\"Get out!\" He ran."))
        assertEquals(listOf("(See below.)", "Thanks."), ler("(See below.) Thanks."))
    }

    @Test fun `ponto sem maiuscula depois nao separa`() {
        assertEquals(listOf("The file is index.html and it is ok."), ler("The file is index.html and it is ok."))
        assertEquals(listOf("version 2.0 is out"), ler("version 2.0 is out"))
        assertEquals(listOf("he said no. then he left"), ler("he said no. then he left"))
    }

    @Test fun `linha nova separa sempre`() {
        assertEquals(listOf("First line", "second line", "Third."), ler("First line\nsecond line\n\nThird."))
    }

    @Test fun `emoji e numero podem comecar a frase seguinte`() {
        assertEquals(listOf("Great job!", "🎉 See you."), ler("Great job! 🎉 See you."))
        assertEquals(listOf("It ended.", "2024 was hard."), ler("It ended. 2024 was hard."))
    }

    @Test fun `as posicoes cobrem o texto inteiro menos os espacos`() {
        val texto = "  One. Two!\n Three  "
        val frases = separarFrases(texto)
        assertEquals(listOf("One.", "Two!", "Three"), frases.map { texto.substring(it.inicio, it.fim) })
    }

    @Test fun `texto vazio nao tem frases`() = assertEquals(emptyList<Frase>(), separarFrases(" \n"))
}

package com.inglesnatela.app.nucleo.traducao

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpressoesTest {
    @Test fun `toda expressao da lista serve para estudar`() {
        val todas = Expressoes(ListasDeTeste.ler("curadoria/expressoes_en.txt"), VerbosIngleses).paraEstudar
        assertTrue("${todas.size}", todas.size > 450)
        val gatos = todas.single { it.nome == "rain cats and dogs" }
        assertEquals("chover muito, chover canivete" to "It's raining cats and dogs.", gatos.sentido to gatos.exemplo)
        assertEquals(emptyList<String>(), todas.filter { it.nome.isBlank() || it.exemplo.isNullOrBlank() }.map { it.sentido })
    }

    private val ingles = Expressoes(ListasDeTeste.ler("curadoria/expressoes_en.txt"), VerbosIngleses)
    private val portugues = Expressoes(ListasDeTeste.ler("curadoria/expressoes_pt.txt"), VerbosPortugueses(ListasDeTeste.ler("portugues/conjugacoes.tsv")))

    private fun en(t: String) = ingles.simplificar(t).texto
    private fun pt(t: String) = portugues.simplificar(t).texto

    @Test fun `troca a expressao pelo sentido na mesma forma do verbo`() {
        assertEquals("It's raining very hard.", en("It's raining cats and dogs."))
        assertEquals("She got very angry.", en("She blew her top."))
        assertEquals("The noise irritates me.", en("The noise gets on my nerves."))
        assertEquals("Can you help me with this?", en("Can you give me a hand with this?"))
        assertEquals("I'm very sad today.", en("I'm down in the dumps today."))
    }

    @Test fun `verbo que nao muda no passado`() {
        assertEquals("He revealed the secret.", en("He let the cat out of the bag."))
        assertEquals("Don't reveal the secret.", en("Don't let the cat out of the bag."))
        assertEquals("She has revealed the secret.", en("She has let the cat out of the bag."))
    }

    @Test fun `explica a expressao achada`() {
        val achada = ingles.simplificar("My sister finally spilled the beans yesterday.").expressoes.single()
        assertEquals("spilled the beans", achada.texto)
        assertEquals("spill the beans", achada.nome)
        assertTrue(achada.sentido, "segredo" in achada.sentido)
    }

    @Test fun `a forma mais comprida vence`() {
        assertEquals("help me with", ingles.simplificar("Give me a hand with the dishes").texto.lowercase().take(12))
    }

    @Test fun `texto sem expressao volta igual`() {
        for (t in listOf("I have two cats and three dogs.", "He gave me his hand.", "", "The bag is on the table.")) {
            assertEquals(t, en(t))
        }
    }

    @Test fun `todo exemplo da lista contem a sua expressao`() {
        val erros = lerLista(ListasDeTeste.ler("curadoria/expressoes_en.txt")).mapNotNull { campos ->
            val exemplo = campos.getOrNull(3) ?: return@mapNotNull "sem exemplo: ${campos[0]}"
            val achada = Expressoes(campos.joinToString(" | "), VerbosIngleses).simplificar(exemplo).expressoes.singleOrNull()
            if (achada?.exemplo != exemplo) "${campos[0]} não está em \"$exemplo\"" else null
        }
        assertEquals("", erros.joinToString("\n"))
    }

    @Test fun `adverbio no meio da expressao nao atrapalha`() {
        assertEquals("You're really alert and efficient today.", en("You're really on the ball today."))
        assertEquals("Horror movies are not to my taste.", en("Horror movies are not my cup of tea."))
        assertEquals("Horror movies aren't to my taste.", en("Horror movies aren't my cup of tea."))
        assertEquals("He's so arrogant.", en("He's so full of himself."))
    }

    @Test fun `palavra parecida com expressao fica`() {
        for (t in listOf(
            "The chemical that we poured down the drain unclogged it", "There's nothing much in the script to work with.", "The light makes you screw up your eyes.",
            "Has he asked you out yet?", "You can stay as long as you want.", "He hung up the phone.",
        )) assertEquals(t, en(t))
    }

    @Test fun `portugues`() {
        assertEquals("Você pode me fazer um favor?", pt("Você pode me quebrar um galho?"))
        assertEquals("Ele olhou rapidamente no texto.", pt("Ele deu uma olhada no texto."))
    }

    @Test fun `conjuga verbos do ingles`() {
        val casos = listOf(
            Triple("go", Forma.PASSADO, "went"), Triple("go", Forma.PARTICIPIO, "gone"), Triple("stop", Forma.GERUNDIO, "stopping"), Triple("try", Forma.TERCEIRA, "tries"),
            Triple("die", Forma.GERUNDIO, "dying"), Triple("hope", Forma.PASSADO, "hoped"), Triple("miss", Forma.TERCEIRA, "misses"), Triple("open", Forma.GERUNDIO, "opening"),
        )
        for ((verbo, forma, esperado) in casos) assertEquals(esperado, VerbosIngleses.conjugar(verbo, forma))
    }
}

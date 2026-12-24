package com.inglesnatela.app.nucleo.pronuncia

import org.junit.Assert.assertEquals
import org.junit.Test

class ComparadorTest {
    /** As palavras erradas, com o que foi ouvido no lugar: "think=sink", "the=". */
    private fun erros(alvo: String, vararg ouvido: String) =
        compararFala(alvo, ouvido.toList()).filter { !it.certa }.joinToString(" ") { "${it.texto}=${it.ouvida.orEmpty()}" }

    @Test fun `jeitos diferentes de escrever o mesmo som`() {
        val iguais = listOf(
            "I'm going to the store" to "i am going to the store",
            "I'm gonna call you" to "I'm going to call you",
            "They can't come, won't they?" to "they cannot come will not they",
            "She'd rather stay." to "she would rather stay",
            "It's John's car" to "it is john's car",
            "I have two cars." to "I have 2 cars",
            "Twenty-five people" to "25 people",
            "The meeting is at 10:30" to "the meeting is at ten thirty",
            "It costs $20." to "it costs twenty dollars",
            "It's 5:00" to "it's five o'clock",
            "Born in 1999" to "born in nineteen ninety-nine",
            "It's 2026" to "it's twenty twenty six",
            "A hundred and five" to "105",
            "2.5 million people" to "two point five million people",
            "50% off" to "fifty percent off",
            "The first day" to "the 1st day",
            "Their car is over there" to "there car is over their",
            "This is for you too" to "this is four you two",
            "My mother-in-law" to "my mother in law",
            "Every day" to "everyday",
            "I can do it anymore" to "I can do it any more",
            "OK, Mr. Smith" to "okay mister smith",
            "My favourite colour" to "my favorite color",
        )
        for ((alvo, ouvido) in iguais) assertEquals("$alvo / $ouvido", "", erros(alvo, ouvido))
    }

    @Test fun `marca so a palavra errada`() {
        assertEquals("the=", erros("I'm going to the store", "i am going to store"))
        assertEquals("think=sink", erros("I think so", "I sink so"))
        assertEquals("two=three", erros("I have two cars", "I have 3 cars"))
        assertEquals("I'm=", erros("I'm going home", "going home"))
        assertEquals("", erros("I think so", "well I think so yes"))
    }

    @Test fun `vale a melhor das hipoteses`() {
        assertEquals("", erros("I think so", "I sink so", "I think so"))
        assertEquals("store=stove", erros("the store", "the stove", "a storm"))
    }

    @Test fun `sem ouvir nada tudo fica por fazer`() {
        assertEquals("Good= morning=", erros("Good morning!"))
        assertEquals("Good= morning=", erros("Good morning!", ""))
    }

    @Test fun `mesma pronuncia no dicionario vale`() {
        val sons = mapOf("bear" to "bɛɹ", "bare" to "bɛɹ")
        assertEquals(true, compararFala("a bear", listOf("a bare")) { sons[it] }.all { it.certa })
        assertEquals(false, compararFala("a bear", listOf("a beer")) { sons[it] }.all { it.certa })
    }

    @Test fun `devolve todas as palavras na ordem e como estavam escritas`() {
        assertEquals(listOf("Hey", "Ana", "it's", "me"), compararFala("Hey, Ana, it's me! 😀", listOf("hey")).map { it.texto })
    }
}

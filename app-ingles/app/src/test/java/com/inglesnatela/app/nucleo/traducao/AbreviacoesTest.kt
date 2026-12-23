package com.inglesnatela.app.nucleo.traducao

import org.junit.Assert.assertEquals
import org.junit.Test

class AbreviacoesTest {
    private val ingles = Abreviacoes(ListasDeTeste.ler("curadoria/abreviacoes_en.txt"))
    private val portugues = Abreviacoes(ListasDeTeste.ler("curadoria/abreviacoes_pt.txt"))

    private fun en(t: String) = ingles.abrir(t).let { "${it.antes}[${it.texto}]${it.depois}" }
    private fun pt(t: String) = portugues.abrir(t).let { "${it.antes}[${it.texto}]${it.depois}" }

    @Test fun `escreve por extenso`() {
        assertEquals("[I don't know what you're talking about] kkk", en("idk what ur talking about lol"))
        assertEquals("[Thanks for your help!]", en("Thx for ur help!"))
        assertEquals("[how are you?]", en("hw r u?"))
        assertEquals("[I'm going with my friends because it's fun]", en("im going w/ my friends b/c its fun"))
    }

    @Test fun `ur vira you're quando faz sentido`() {
        assertEquals("[you're so funny]", en("ur so funny"))
        assertEquals("[is this your car]", en("is this ur car"))
    }

    @Test fun `reacao nas pontas sai da frase e volta traduzida`() {
        assertEquals("kkk[]", en("lol"))
        assertEquals("Meu Deus, [that's crazy]", en("Omg, that's crazy"))
        assertEquals("[That's crazy] kkkkk 😂", en("That's crazy lmao 😂"))
        assertEquals("[Tudo bem, obrigado!]", pt("Blz, vlw!"))
        assertEquals("[eu não sei] haha", pt("eu n sei kkk"))
    }

    @Test fun `chamar alguem so vale com virgula`() {
        assertEquals("Cara, [that was close]", en("Man, that was close"))
        assertEquals("[The man left]", en("The man left"))
        assertEquals("[Man is mortal.]", en("Man is mortal."))
        assertEquals("[Thanks], mano!", en("Thanks, bro!"))
        assertEquals("[My brother is here]", en("My bro is here"))
        assertEquals("Urgente: [the game was moved]", en("Breaking: the game was moved"))
    }

    @Test fun `nao mexe em palavra de verdade nem em link ou pessoa`() {
        for (t in listOf("Send me an IM", "@idk posted this", "See www.idk.com", "R-rated movie", "Plan B", "He lives in OK City", "IT department",
            "refilling an ATM at Newport", "the letter u", "another bout of blues", "never give up its right to vote", "its very masculine characters", "Man: \"What is that?\""))
            assertEquals("[$t]", en(t))
    }

    @Test fun `portugues da internet`() {
        assertEquals("[você vai vir hoje?]", pt("vc vai vir hj?"))
        assertEquals("[Não sei o que você quer]", pt("N sei oq vc quer"))
        assertEquals("[isso é bom demais]", pt("isso é bom d+"))
    }
}

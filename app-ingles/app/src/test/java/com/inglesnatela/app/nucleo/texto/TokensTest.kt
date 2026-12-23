package com.inglesnatela.app.nucleo.texto

import com.inglesnatela.app.nucleo.texto.TipoDeToken.EMOJI
import com.inglesnatela.app.nucleo.texto.TipoDeToken.LINK
import com.inglesnatela.app.nucleo.texto.TipoDeToken.MENCAO
import com.inglesnatela.app.nucleo.texto.TipoDeToken.NUMERO
import com.inglesnatela.app.nucleo.texto.TipoDeToken.OUTRO
import com.inglesnatela.app.nucleo.texto.TipoDeToken.PALAVRA
import org.junit.Assert.assertEquals
import org.junit.Test

class TokensTest {
    private fun ler(texto: String) = tokenizar(texto).map { it.texto to it.tipo }

    @Test fun `contracao e palavra composta sao uma palavra so`() {
        assertEquals(listOf("don't" to PALAVRA), ler("don't"))
        assertEquals(listOf("don’t" to PALAVRA), ler("don’t"))
        assertEquals(listOf("mother-in-law" to PALAVRA), ler("mother-in-law"))
        assertEquals(listOf("guarda-chuva" to PALAVRA), ler("guarda-chuva"))
    }

    @Test fun `aspas e pontuacao ficam fora da palavra`() {
        assertEquals(
            listOf("'" to OUTRO, "Hello" to PALAVRA, "'" to OUTRO, "," to OUTRO, "she" to PALAVRA, "said" to PALAVRA, "—" to OUTRO, "twice" to PALAVRA, "." to OUTRO),
            ler("'Hello', she said — twice."),
        )
    }

    @Test fun `link mencao e hashtag nao sao quebrados`() {
        assertEquals(
            listOf("See" to PALAVRA, "https://x.com/a_b/status/1?s=19" to LINK, "," to OUTRO, "@addy_osmani" to MENCAO, "#100DaysOfCode" to MENCAO, "!" to OUTRO),
            ler("See https://x.com/a_b/status/1?s=19, @addy_osmani #100DaysOfCode!"),
        )
        assertEquals(listOf("(" to OUTRO, "www.site.com.br/pagina" to LINK, ")" to OUTRO, "." to OUTRO), ler("(www.site.com.br/pagina)."))
        assertEquals(listOf("fulano@site.com" to LINK), ler("fulano@site.com"))
        assertEquals(listOf("github.com/ggerganov" to LINK), ler("github.com/ggerganov"))
    }

    @Test fun `frase sem espaco depois do ponto nao vira link`() {
        assertEquals(listOf("done" to PALAVRA, "." to OUTRO, "Now" to PALAVRA), ler("done.Now"))
        assertEquals(listOf("e.g" to PALAVRA, "." to OUTRO), ler("e.g."))
    }

    @Test fun `numeros com separador unidade ou ordinal ficam inteiros`() {
        assertEquals(
            listOf("12:45" to NUMERO, "R$" to OUTRO, "1.250,90" to NUMERO, "3.5k" to NUMERO, "1st" to NUMERO, "50" to NUMERO, "%" to OUTRO, "24/7" to NUMERO, "." to OUTRO),
            ler("12:45 R$ 1.250,90 3.5k 1st 50% 24/7."),
        )
    }

    @Test fun `emoji composto e um token so`() {
        assertEquals(listOf("oi" to PALAVRA, "👨‍👩‍👧" to EMOJI, "🇧🇷" to EMOJI, "👍🏽" to EMOJI, "❤️" to EMOJI), ler("oi 👨‍👩‍👧🇧🇷👍🏽❤️"))
    }

    @Test fun `posicoes permitem remontar o texto`() {
        val texto = "  Oi,  tudo\nbem? 👍🏽 https://a.co "
        val tokens = tokenizar(texto)
        for (t in tokens) assertEquals(t.texto, texto.substring(t.inicio, t.fim))
        assertEquals(texto.filterNot { it.isWhitespace() }, tokens.joinToString("") { it.texto })
    }

    @Test fun `texto vazio nao tem tokens`() = assertEquals(emptyList<Token>(), tokenizar(" \n "))
}

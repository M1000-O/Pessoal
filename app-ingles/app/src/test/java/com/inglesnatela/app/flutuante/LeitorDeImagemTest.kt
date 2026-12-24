package com.inglesnatela.app.flutuante

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LeitorDeImagemTest {
    private fun linha(y: Int, texto: String, inclinacao: Float = 0f, certeza: Float = 0.9f): LinhaLida {
        var x = 40
        return LinhaLida(texto.split(" ").map { p -> PalavraLida(p, Area(x, y, x + p.length * 20, y + 40), certeza).also { x += (p.length + 1) * 20 } }, inclinacao)
    }

    @Test fun `cada bloco vira um texto com o lugar de cada palavra`() {
        val textos = textosDaImagem(listOf(listOf(linha(100, "The driver must"), linha(150, "arrive early.")), listOf(linha(400, "Accept load"))))
        assertEquals(listOf("The driver must arrive early.", "Accept load"), textos.map { it.texto })
        assertEquals(listOf(0, 0, 0, 1, 1), textos[0].pedacos.map { it.linha })
        assertEquals(Area(40, 100, 340, 190), textos[0].area)
        assertEquals(OrigemDoTexto.IMAGEM, textos[0].origem)
    }

    @Test fun `texto inclinado ou de pe fica de fora`() {
        val textos = textosDaImagem(listOf(listOf(linha(100, "Summer sale", inclinacao = 24f)), listOf(linha(300, "Exit", inclinacao = -90f)), listOf(linha(500, "Straight on", inclinacao = 2.5f))))
        assertEquals(listOf("Straight on"), textos.map { it.texto })
    }

    @Test fun `um desenho lido como letra fica de fora, a nao ser que o app confirme`() {
        val imagem = textosDaImagem(listOf(listOf(linha(100, "Ilo Oo", certeza = 0.3f)), listOf(linha(300, "Free shipping", certeza = 0.85f)), listOf(linha(500, "Settings", certeza = 0.35f))))
        val app = TextoNaTela("Settings", Area(20, 480, 900, 560), OrigemDoTexto.APP)
        assertEquals(listOf("Free shipping", "Settings"), juntarTextos(listOf(app), imagem).map { it.texto })
    }

    @Test fun `quando a biblioteca nao diz a certeza vale o que ela leu`() {
        assertEquals(listOf("Free shipping"), juntarTextos(emptyList(), textosDaImagem(listOf(listOf(linha(300, "Free shipping", certeza = 0f))))).map { it.texto })
    }

    @Test fun `imagem sem letra nenhuma da uma lista vazia`() = assertTrue(textosDaImagem(emptyList()).isEmpty() && textosDaImagem(listOf(emptyList())).isEmpty())
}

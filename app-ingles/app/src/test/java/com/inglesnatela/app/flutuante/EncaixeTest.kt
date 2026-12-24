package com.inglesnatela.app.flutuante

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.ceil

class EncaixeTest {
    /** Cada letra tem meio tamanho de largura e cada linha tem 1,2 tamanho de altura. */
    private class Regua(val letras: Int) : Medida {
        override fun largura(letra: Float) = letras * letra * 0.5f
        override fun altura(letra: Float, largura: Int) = ceil(ceil(largura(letra) / largura) * letra * 1.2f).toInt()
    }

    private val tela = Area(0, 0, 1000, 2000)

    @Test fun `texto que cabe fica do tamanho e no lugar do original`() {
        val e = encaixar(Area(100, 100, 300, 124), 20f, espaco = Area(100, 100, 300, 124), livre = tela, Regua(18))
        assertEquals(20f, e.letra, 0f)
        assertEquals(100, e.area.esquerda)
        assertTrue("cobre todo o original: ${e.area}", e.area.cobre(Area(100, 100, 300, 124)) == 1f)
        assertFalse(e.cortado)
    }

    @Test fun `texto maior cresce para o lado antes de encolher`() {
        val e = encaixar(Area(100, 100, 300, 124), 20f, espaco = Area(100, 100, 300, 124), livre = Area(90, 90, 700, 130), Regua(40))
        assertEquals(20f, e.letra, 0f)
        assertEquals(100, e.area.esquerda)
        assertTrue("${e.area}", e.area.direita in 500..510)
        assertEquals("continua em uma linha", 24, e.area.altura)
    }

    @Test fun `texto no meio de um botao cresce para os dois lados`() {
        val e = encaixar(Area(400, 100, 600, 124), 20f, espaco = Area(200, 80, 800, 144), livre = Area(210, 84, 790, 140), Regua(40))
        assertEquals(20f, e.letra, 0f)
        assertEquals(Lado.MEIO, e.lado)
        assertEquals(500, e.area.meioX)
        assertTrue("${e.area}", e.area.largura in 400..412)
    }

    @Test fun `texto encostado na direita cresce para a esquerda`() {
        val e = encaixar(Area(850, 100, 990, 124), 20f, espaco = Area(200, 100, 1000, 124), livre = Area(300, 90, 1000, 130), Regua(30))
        assertEquals(Lado.DIREITA, e.lado)
        assertEquals(990, e.area.direita)
        assertTrue("${e.area}", e.area.esquerda in 684..692)
    }

    @Test fun `sem espaco dos lados desce para mais linhas`() {
        val e = encaixar(Area(100, 100, 300, 124), 20f, espaco = Area(100, 100, 300, 124), livre = Area(100, 100, 304, 400), Regua(60))
        assertTrue("letra ${e.letra}", e.letra >= 16f)
        assertTrue("${e.area}", e.area.altura > 24 && e.area.base <= 400)
        assertFalse(e.cortado)
    }

    @Test fun `sem espaco nenhum encolhe, mas nunca fica ilegivel`() {
        val apertado = Area(100, 100, 300, 124)
        val pouco = encaixar(apertado, 20f, espaco = apertado, livre = apertado, Regua(25))
        assertTrue("letra ${pouco.letra}", pouco.letra in 15f..16.1f)
        assertFalse(pouco.cortado)
        val muito = encaixar(apertado, 20f, espaco = apertado, livre = apertado, Regua(90))
        assertEquals(12f, muito.letra, 0.01f)
        assertTrue("o resto fica para o cartão", muito.cortado)
        assertEquals(apertado.altura, muito.area.altura)
    }

    @Test fun `paragrafo usa a folga de baixo sem encostar no seguinte`() {
        // Dez linhas de 25 letras viram treze.
        val e = encaixar(Area(0, 0, 250, 240), 20f, espaco = Area(0, 0, 250, 240), livre = Area(0, 0, 252, 260), Regua(300))
        assertFalse(e.cortado)
        assertTrue("${e.area}", e.area.base <= 260)
        assertTrue("letra ${e.letra}", e.letra >= 16f)
    }

    // --- O tamanho da letra pelo que a imagem mostra ---

    private fun lido(vararg linhas: Pair<String, Area>) =
        TextoNaTela(linhas.joinToString(" ") { it.first }, linhas.map { it.second }.reduce(Area::com), OrigemDoTexto.IMAGEM, linhas.mapIndexed { n, (t, a) -> PedacoLido(t, a, n) })

    @Test fun `a altura das letras diz o tamanho, com ou sem perna para baixo`() {
        // Tudo escrito com letra de tamanho 40, com a base das letras em y = 100.
        assertEquals(40f, linhasDoTexto(lido("Reload" to Area(0, 71, 100, 100))).letra, 2f)
        assertEquals(40f, linhasDoTexto(lido("Loading" to Area(0, 70, 100, 108))).letra, 2f)
        assertEquals(40f, linhasDoTexto(lido("summer" to Area(0, 79, 100, 100))).letra, 2f)
        assertEquals(40f, linhasDoTexto(lido("pages" to Area(0, 79, 100, 108))).letra, 2f)
    }

    @Test fun `a caixa vai do alto da primeira linha ao pe da ultima, com ou sem letra comprida`() {
        for (t in listOf("Reload" to Area(0, 71, 100, 100), "Loading" to Area(0, 70, 100, 108), "summer" to Area(0, 79, 100, 100))) {
            val area = linhasDoTexto(lido(t)).area
            assertEquals("${t.first}: $area", 63f, area.topo.toFloat(), 3f)
            assertEquals("${t.first}: $area", 110f, area.base.toFloat(), 3f)
        }
        val duas = linhasDoTexto(lido("Reload" to Area(0, 71, 100, 100), "loading" to Area(0, 122, 100, 160)))
        assertEquals(40f, duas.letra, 2f)
        assertTrue("${duas.area}", duas.area.topo in 60..66 && duas.area.base in 159..165)
    }

    @Test fun `quando o app informa o tamanho vale o dele`() {
        val t = lido("Reload" to Area(0, 60, 100, 110)).copy(letra = 33f)
        assertEquals(33f, linhasDoTexto(t).letra)
        assertEquals(Area(0, 60, 100, 110), linhasDoTexto(t).area)
    }
}

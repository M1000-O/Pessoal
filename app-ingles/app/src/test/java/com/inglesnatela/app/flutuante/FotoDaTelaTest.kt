package com.inglesnatela.app.flutuante

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.Typeface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
class FotoDaTelaTest {
    private val imagem = Bitmap.createBitmap(1000, 600, Bitmap.Config.ARGB_8888)
    private val pincel = Canvas(imagem)
    private val foto = FotoDaTela(imagem)
    private val tudo = Area(0, 0, 1000, 600)

    /** Escreve e devolve onde as letras ficaram. */
    private fun escrever(texto: String, x: Int, y: Int, tamanho: Float, cor: Int): Area {
        val tinta = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = tamanho; color = cor }
        pincel.drawText(texto, x.toFloat(), y.toFloat(), tinta)
        val r = Rect().also { tinta.getTextBounds(texto, 0, texto.length, it) }
        return Area(x + r.left, y + r.top, x + r.right, y + r.bottom)
    }

    private fun parecida(esperada: Int, veio: Int, folga: Int = 24) {
        val diferenca = maxOf(abs(Color.red(esperada) - Color.red(veio)), abs(Color.green(esperada) - Color.green(veio)), abs(Color.blue(esperada) - Color.blue(veio)))
        assertTrue("esperava #%06X, veio #%06X".format(esperada and 0xFFFFFF, veio and 0xFFFFFF), diferenca <= folga)
    }

    @Test fun `acha a cor do fundo e a da letra`() {
        pincel.drawColor(Color.WHITE)
        val area = escrever("Book your load now", 40, 100, 36f, Color.rgb(20, 20, 30))
        val cores = foto.cores(area)
        parecida(Color.WHITE, cores.fundo, 2)
        parecida(Color.rgb(20, 20, 30), cores.letra)
    }

    @Test fun `texto claro em botao colorido`() {
        pincel.drawColor(Color.WHITE)
        pincel.drawRoundRect(20f, 40f, 500f, 140f, 20f, 20f, Paint().apply { color = Color.rgb(0, 90, 200) })
        val cores = foto.cores(escrever("Accept", 60, 105, 40f, Color.WHITE))
        parecida(Color.rgb(0, 90, 200), cores.fundo, 2)
        parecida(Color.WHITE, cores.letra)
    }

    @Test fun `letra miuda, feita quase so de meio-tom, ainda sai na cor certa`() {
        pincel.drawColor(Color.rgb(18, 18, 18))
        parecida(Color.rgb(230, 230, 230), foto.cores(escrever("Last updated two hours ago", 40, 100, 18f, Color.rgb(230, 230, 230))).letra, 60)
    }

    @Test fun `texto que quase nao se distingue vira preto ou branco`() {
        pincel.drawColor(Color.rgb(250, 250, 250))
        assertEquals(Color.BLACK, foto.cores(escrever("Terms apply", 40, 100, 30f, Color.rgb(215, 215, 215))).letra)
        pincel.drawColor(Color.rgb(10, 10, 10))
        assertEquals(Color.WHITE, foto.cores(escrever("Terms apply", 40, 100, 30f, Color.rgb(45, 45, 45))).letra)
    }

    @Test fun `em cima de uma foto a letra continua legivel`() {
        pincel.drawPaint(Paint().apply { shader = LinearGradient(0f, 0f, 1000f, 600f, Color.rgb(30, 60, 90), Color.rgb(200, 120, 60), Shader.TileMode.CLAMP) })
        val cores = foto.cores(escrever("Summer in Texas", 300, 300, 60f, Color.WHITE))
        assertTrue("contraste ${contraste(cores.fundo, cores.letra)}", contraste(cores.fundo, cores.letra) >= 3)
    }

    @Test fun `sabe se ha alguma coisa desenhada`() {
        pincel.drawColor(Color.WHITE)
        val area = escrever("Hello", 40, 100, 40f, Color.BLACK)
        assertTrue(foto.temDesenho(area))
        assertFalse(foto.temDesenho(Area(400, 300, 700, 400)))
        assertFalse("fora da tela não há nada", foto.temDesenho(Area(2000, 2000, 2100, 2100)))
    }

    @Test fun `tela protegida sai toda preta`() {
        pincel.drawColor(Color.BLACK)
        assertTrue(foto.lisa(Area(0, 0, 1000, 600)))
        escrever("Balance", 40, 100, 30f, Color.GRAY)
        assertFalse(foto.lisa(Area(0, 0, 1000, 600)))
    }

    @Test fun `o texto pode crescer ate a borda do botao, o desenho ou o texto vizinho`() {
        pincel.drawColor(Color.WHITE)
        pincel.drawRect(20f, 40f, 500f, 140f, Paint().apply { color = Color.rgb(0, 90, 200) })
        val area = escrever("Accept", 60, 105, 40f, Color.WHITE)
        val livre = foto.folga(area, Area(0, 0, 1000, 600))
        assertTrue("$livre", livre.esquerda in 20..30 && livre.direita in 490..500)
        assertTrue("$livre", livre.topo in 40..50 && livre.base in 130..140)

        val esquerda = escrever("Status", 40, 300, 40f, Color.BLACK)
        val direita = escrever("Delivered", 600, 300, 40f, Color.BLACK)
        assertTrue("${foto.folga(esquerda, Area(0, 0, 1000, 600))} $direita", foto.folga(esquerda, Area(0, 0, 1000, 600)).direita in direita.esquerda - 12..direita.esquerda)
        assertEquals("não passa do limite", 400, foto.folga(esquerda, Area(0, 0, 400, 600)).direita)
    }

    @Test fun `nao passa da beirada de um cartao branco em fundo quase branco`() {
        pincel.drawColor(Color.rgb(246, 247, 250))
        pincel.drawRoundRect(20f, 20f, 700f, 200f, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        val livre = foto.folga(escrever("Chicago", 40, 100, 36f, Color.BLACK), tudo)
        assertTrue("$livre", livre.direita in 690..701 && livre.base in 190..201 && livre.esquerda in 19..30)
        assertTrue(foto.descida(Area(40, 70, 400, 110), tudo) in 190..201)
    }

    @Test fun `a tinta que a leitura deixou de fora nao impede o texto de crescer`() {
        pincel.drawColor(Color.WHITE)
        pincel.drawRect(20f, 40f, 800f, 140f, Paint().apply { color = Color.rgb(0, 90, 200) })
        val letras = escrever("Check your trip.", 60, 105, 40f, Color.WHITE)
        // O leitor de imagem corta a beirada das letras e às vezes o ponto final.
        val lida = letras.copy(esquerda = letras.esquerda + 2, direita = letras.direita - 8)
        assertTrue("sem a folga ele para na própria letra", foto.folga(lida, tudo).direita < letras.direita)
        val livre = foto.folga(lida, tudo, rente = 10)
        assertTrue("direita ${livre.direita}", livre.direita in 795..800)
        assertTrue("esquerda ${livre.esquerda}", livre.esquerda in 20..25)
        // Já um desenho encostado no texto continua protegido.
        pincel.drawRect(letras.direita + 2f, 50f, letras.direita + 60f, 130f, Paint().apply { color = Color.RED })
        assertEquals(lida.direita, foto.folga(lida, tudo, rente = 10).direita)
    }

    @Test fun `um degrade suave continua sendo espaco livre`() {
        pincel.drawPaint(Paint().apply { shader = LinearGradient(0f, 0f, 1000f, 0f, Color.rgb(40, 60, 160), Color.rgb(70, 90, 190), Shader.TileMode.CLAMP) })
        val livre = foto.folga(escrever("Summer sale", 40, 100, 36f, Color.WHITE), tudo)
        assertTrue("$livre", livre.direita > 600)
    }

    @Test fun `percebe quando o texto esta em negrito`() {
        val errados = ArrayList<String>()
        val cores = listOf(Color.WHITE to Color.rgb(20, 20, 30), Color.rgb(18, 18, 18) to Color.rgb(230, 230, 230), Color.rgb(0, 90, 200) to Color.WHITE, Color.WHITE to Color.rgb(110, 118, 130))
        for (letra in listOf(22f, 28f, 36f, 48f, 70f)) for ((fundo, cor) in cores) for (texto in listOf("Available loads", "Chicago, IL to Dallas, TX", "Decline", "All", "Pick up by 8:00 AM tomorrow")) for (negrito in listOf(false, true)) {
            pincel.drawColor(fundo)
            val tinta = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = letra; color = cor; typeface = if (negrito) Typeface.DEFAULT_BOLD else Typeface.DEFAULT }
            var x = 40f
            val pedacos = texto.split(" ").mapIndexed { n, p ->
                pincel.drawText(p, x, 200f, tinta)
                val r = Rect().also { tinta.getTextBounds(p, 0, p.length, it) }
                PedacoLido(p, Area((x + r.left).toInt(), 200 + r.top, (x + r.right).toInt() + 1, 200 + r.bottom), 0, n).also { x += tinta.measureText("$p ") }
            }
            val t = TextoNaTela(texto, pedacos.map { it.area }.reduce(Area::com), OrigemDoTexto.IMAGEM, pedacos)
            if (foto.negrito(t, linhasDoTexto(t).letra) != negrito) errados += "$texto $letra negrito=$negrito"
        }
        assertTrue("${errados.size} de 200: $errados", errados.size <= 4)
    }
}

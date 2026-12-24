package com.inglesnatela.app.flutuante

import android.graphics.Bitmap
import android.graphics.Color
import androidx.core.graphics.ColorUtils
import kotlin.math.max
import kotlin.math.min

/** A cor atrás de um texto e a das letras dele. */
data class CoresDoTexto(val fundo: Int, val letra: Int)

fun contraste(a: Int, b: Int): Double = ColorUtils.calculateContrast(a or OPACO, b or OPACO)

private const val OPACO = 0xFF000000.toInt()

/** A imagem da tela na hora da leitura: diz de que cor é cada texto e onde há espaço vazio em volta dele. */
class FotoDaTela(private val imagem: Bitmap) {
    private val tudo = Area(0, 0, imagem.width, imagem.height)

    fun cores(area: Area): CoresDoTexto {
        val fundo = fundo(area)
        val letra = letra(pontos(area), fundo)
        return CoresDoTexto(fundo, if (letra != null && contraste(fundo, letra) >= CONTRASTE_MINIMO) letra else if (contraste(fundo, Color.WHITE) >= contraste(fundo, Color.BLACK)) Color.WHITE else Color.BLACK)
    }

    /** Se há letras ou algum desenho em [area]. */
    fun temDesenho(area: Area): Boolean {
        val p = pontos(area)
        if (p.isEmpty()) return false
        val fundo = maisComum(p)
        return p.count { diferenca(it, fundo) > OUTRA_COR } > p.size * 0.02f
    }

    /** Uma cor só, a não ser por [folga] dos pontos. É como sai a foto de um app protegido, como o do banco. */
    fun lisa(area: Area, folga: Float = 0.001f): Boolean {
        val p = pontos(area)
        if (p.isEmpty()) return true
        val fundo = maisComum(p)
        return p.count { diferenca(it, fundo) > MESMA_COR } <= p.size * folga
    }

    /** Até onde um texto pode crescer, dentro de [limite], sem passar por cima de nada que esteja desenhado. */
    fun folga(area: Area, limite: Area): Area {
        val dentro = limite.cruzada(tudo)
        val base = area.cruzada(dentro)
        if (base.tamanho == 0L) return area
        val fundo = fundo(area)
        // Um passo de dois em dois pontos: uma borda de um ponto só ainda aparece na conta da faixa.
        fun andar(de: Int, ate: Int, faixa: (Int, Int) -> Area): Int {
            var x = de
            val passo = if (ate > de) PASSO else -PASSO
            while (x != ate) {
                val y = if (passo > 0) min(x + passo, ate) else max(x + passo, ate)
                if (!livre(faixa(min(x, y), max(x, y)), fundo)) break
                x = y
            }
            return x
        }
        val direita = andar(base.direita, dentro.direita) { a, b -> Area(a, base.topo, b, base.base) }
        val esquerda = andar(base.esquerda, dentro.esquerda) { a, b -> Area(a, base.topo, b, base.base) }
        val embaixo = andar(base.base, dentro.base) { a, b -> Area(base.esquerda, a, base.direita, b) }
        val emcima = andar(base.topo, dentro.topo) { a, b -> Area(base.esquerda, a, base.direita, b) }
        return Area(esquerda, emcima, direita, embaixo).com(area)
    }

    /** Até onde uma caixa do tamanho de [area] pode descer dentro de [limite] sem cobrir nada. */
    fun descida(area: Area, limite: Area): Int {
        val fundo = fundo(area)
        var y = area.base
        while (y < limite.base && livre(Area(area.esquerda, y, area.direita, min(y + PASSO, limite.base)).cruzada(tudo), fundo)) y += PASSO
        return min(y, max(limite.base, area.base))
    }

    private fun livre(faixa: Area, fundo: Int): Boolean = inteira(faixa).let { p -> p.count { diferenca(it, fundo) > OUTRA_COR } <= p.size / 50 }

    /** A cor mais comum em volta das letras; no meio delas o próprio texto poderia ganhar. */
    private fun fundo(area: Area): Int {
        val fora = area.folgada(3).cruzada(tudo)
        val dentro = area.folgada(1).cruzada(tudo)
        val moldura = inteira(Area(fora.esquerda, fora.topo, fora.direita, dentro.topo)) + inteira(Area(fora.esquerda, dentro.base, fora.direita, fora.base)) +
            inteira(Area(fora.esquerda, dentro.topo, dentro.esquerda, dentro.base)) + inteira(Area(dentro.direita, dentro.topo, fora.direita, dentro.base))
        return maisComum(if (moldura.isEmpty()) pontos(area) else moldura)
    }

    /** A cor das letras: a média dos pontos mais distantes do fundo, porque a beirada de cada letra é meio-tom. */
    private fun letra(pontos: IntArray, fundo: Int): Int? {
        val outros = pontos.filter { diferenca(it, fundo) > OUTRA_COR }.sortedByDescending { diferenca(it, fundo) }
        return if (outros.isEmpty()) null else media(outros.take(max(1, outros.size / 10)))
    }

    /** Uma amostra de [area] que não passa de [AMOSTRA] pontos: pula linhas inteiras nas áreas grandes. */
    private fun pontos(area: Area): IntArray {
        val a = area.cruzada(tudo)
        if (a.tamanho == 0L) return IntArray(0)
        val pulo = (a.tamanho / AMOSTRA).toInt() + 1
        val linhas = a.topo until a.base step pulo
        val p = IntArray(linhas.count() * a.largura)
        for ((n, y) in linhas.withIndex()) imagem.getPixels(p, n * a.largura, a.largura, a.esquerda, y, a.largura, 1)
        return p
    }

    private fun inteira(a: Area): IntArray = if (a.tamanho == 0L) IntArray(0) else IntArray(a.tamanho.toInt()).also { imagem.getPixels(it, 0, a.largura, a.esquerda, a.topo, a.largura, a.altura) }

    /** A média do grupo de cores parecidas mais numeroso. */
    private fun maisComum(pontos: IntArray): Int {
        if (pontos.isEmpty()) return Color.BLACK
        fun grupo(c: Int) = (Color.red(c) shr 4 shl 8) or (Color.green(c) shr 4 shl 4) or (Color.blue(c) shr 4)
        val quantos = IntArray(4096)
        for (p in pontos) quantos[grupo(p)]++
        val maior = quantos.indices.maxBy { quantos[it] }
        return media(pontos.filter { grupo(it) == maior })
    }

    private fun media(cores: List<Int>): Int = Color.rgb(cores.sumOf { Color.red(it) } / cores.size, cores.sumOf { Color.green(it) } / cores.size, cores.sumOf { Color.blue(it) } / cores.size)

    private fun diferenca(a: Int, b: Int): Int {
        val r = Color.red(a) - Color.red(b)
        val g = Color.green(a) - Color.green(b)
        val z = Color.blue(a) - Color.blue(b)
        return r * r + g * g + z * z
    }

    private companion object {
        const val AMOSTRA = 40_000L
        const val PASSO = 2
        const val CONTRASTE_MINIMO = 3.0
        /** Diferenças ao quadrado: até 10 é a mesma cor, acima de 28 é outra. */
        const val MESMA_COR = 10 * 10
        const val OUTRA_COR = 28 * 28
    }
}

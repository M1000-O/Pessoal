package com.inglesnatela.app.flutuante

import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import kotlin.math.max

/** Mede e monta um texto com a letra do próprio Android, para a tradução parecer parte da tela. */
class TextoMontado(private val texto: String, negrito: Boolean = false) : Medida {
    private val tinta = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply { typeface = if (negrito) Typeface.DEFAULT_BOLD else Typeface.DEFAULT }
    private val linhas = texto.lines()
    private val palavras = Regex("[^\\s/-]+[/-]?").findAll(texto).map { it.value }.toList()

    override fun largura(letra: Float): Float {
        tinta.textSize = letra
        return linhas.maxOf(tinta::measureText)
    }

    override fun altura(letra: Float, largura: Int): Int {
        tinta.textSize = letra
        // Palavra quebrada no meio não se lê; melhor uma letra menor.
        return if (palavras.any { tinta.measureText(it) > largura }) NAO_CABE else montar(letra, largura, Lado.ESQUERDA).height
    }

    /** O texto pronto para desenhar. Se nem na menor letra ele coube, termina em reticências. */
    fun montar(encaixe: Encaixe, cor: Int): StaticLayout {
        tinta.color = cor
        val (area, letra, lado, cortado) = encaixe
        if (cortado) return montar(letra, area.largura, lado, linhas = max(1, (area.altura / montar(letra, area.largura, lado, 1).height.toFloat()).toInt()))
        val justo = montar(letra, area.largura, lado)
        // Sobrou altura: as linhas respiram, como no texto original.
        val sobra = (area.altura - justo.height).toFloat() / justo.lineCount
        return if (justo.lineCount == 1 || sobra < 1) justo else montar(letra, area.largura, lado, entreLinhas = sobra.coerceAtMost(letra * 0.4f))
    }

    private fun montar(letra: Float, largura: Int, lado: Lado, linhas: Int = Int.MAX_VALUE, entreLinhas: Float = 0f): StaticLayout {
        tinta.textSize = letra
        return StaticLayout.Builder.obtain(texto, 0, texto.length, TextPaint(tinta), max(1, largura))
            .setAlignment(when (lado) { Lado.ESQUERDA -> Layout.Alignment.ALIGN_NORMAL; Lado.MEIO -> Layout.Alignment.ALIGN_CENTER; Lado.DIREITA -> Layout.Alignment.ALIGN_OPPOSITE })
            .setIncludePad(false).setLineSpacing(entreLinhas, 1f).setMaxLines(linhas).setEllipsize(TextUtils.TruncateAt.END).build()
    }

    private companion object {
        const val NAO_CABE = Int.MAX_VALUE / 2
    }
}

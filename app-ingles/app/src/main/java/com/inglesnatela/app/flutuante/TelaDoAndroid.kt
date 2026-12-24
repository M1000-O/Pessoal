package com.inglesnatela.app.flutuante

import android.graphics.Rect
import android.graphics.RectF
import android.os.Build
import android.os.Bundle
import android.os.Parcelable
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeInfo.EXTRA_DATA_RENDERING_INFO_KEY
import android.view.accessibility.AccessibilityNodeInfo.EXTRA_DATA_TEXT_CHARACTER_LOCATION_ARG_LENGTH
import android.view.accessibility.AccessibilityNodeInfo.EXTRA_DATA_TEXT_CHARACTER_LOCATION_ARG_START_INDEX
import android.view.accessibility.AccessibilityNodeInfo.EXTRA_DATA_TEXT_CHARACTER_LOCATION_KEY
import android.view.accessibility.AccessibilityWindowInfo
import kotlin.math.min
import kotlin.math.roundToInt

/** As janelas abertas, da que está na frente para a de trás, do jeito que o resto do app entende. */
fun List<AccessibilityWindowInfo>.comoJanelas(): List<Janela> = map { j ->
    val tipo = when (j.type) {
        AccessibilityWindowInfo.TYPE_APPLICATION -> TipoDeJanela.APP
        AccessibilityWindowInfo.TYPE_INPUT_METHOD -> TipoDeJanela.TECLADO
        AccessibilityWindowInfo.TYPE_SYSTEM -> TipoDeJanela.SISTEMA
        else -> TipoDeJanela.OUTRA
    }
    Janela(tipo, Rect().also(j::getBoundsInScreen).comoArea()) { j.root?.comoNo() }
}

/** Os filhos só são pedidos ao outro app quando alguém passa por eles. */
fun AccessibilityNodeInfo.comoNo(): No = No(
    area = Rect().also(::getBoundsInScreen).comoArea(),
    texto = (text?.takeIf { it.isNotEmpty() } ?: hintText)?.toString(),
    descricao = contentDescription?.toString(),
    classe = className?.toString().orEmpty(),
    visivel = isVisibleToUser,
    senha = isPassword,
    clicavel = isClickable,
    filhos = (0 until childCount).asSequence().mapNotNull(::getChild).map { it.comoNo() },
    app = packageName?.toString(),
    detalhes = ::detalhesDoTexto,
)

fun Rect.comoArea() = Area(left, top, right, bottom)

/** Pergunta ao app o tamanho e o lugar de cada letra. Nem todo app sabe responder. */
private fun AccessibilityNodeInfo.detalhesDoTexto(): DetalhesDoTexto? {
    val quantas = min(text?.length ?: 0, MAXIMO_DE_LETRAS)
    val sabe = availableExtraData
    if (quantas == 0 || EXTRA_DATA_TEXT_CHARACTER_LOCATION_KEY !in sabe) return null
    val pedido = Bundle().apply { putInt(EXTRA_DATA_TEXT_CHARACTER_LOCATION_ARG_START_INDEX, 0); putInt(EXTRA_DATA_TEXT_CHARACTER_LOCATION_ARG_LENGTH, quantas) }
    if (!refreshWithExtraData(EXTRA_DATA_TEXT_CHARACTER_LOCATION_KEY, pedido)) return null
    @Suppress("DEPRECATION")
    val letras = extras.getParcelableArray(EXTRA_DATA_TEXT_CHARACTER_LOCATION_KEY) ?: return null
    val letra = if (Build.VERSION.SDK_INT >= 30 && EXTRA_DATA_RENDERING_INFO_KEY in sabe && refreshWithExtraData(EXTRA_DATA_RENDERING_INFO_KEY, Bundle())) extraRenderingInfo?.textSizeInPx?.takeIf { it > 0 } else null
    return DetalhesDoTexto(letra, lugaresDasLetras(letras))
}

/** A letra que está fora da tela vem sem lugar. */
fun lugaresDasLetras(letras: Array<out Parcelable?>): List<Area?> =
    letras.map { (it as? RectF)?.run { Area(left.roundToInt(), top.roundToInt(), right.roundToInt(), bottom.roundToInt()) } }

/** Um livro inteiro em um texto só não pode travar o outro app; o resto está fora da tela. */
private const val MAXIMO_DE_LETRAS = 5000

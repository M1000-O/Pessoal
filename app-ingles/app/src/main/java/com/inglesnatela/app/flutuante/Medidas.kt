package com.inglesnatela.app.flutuante

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Point
import android.os.Build
import android.view.Surface
import android.view.WindowInsets.Type
import android.view.WindowManager
import kotlin.math.min

/** O tamanho da tela e do que sobra nela. */
data class Medidas(
    val tela: Area,
    /** Sem as barras do Android e o recorte da câmera. */
    val livre: Area,
    /** Sem os três botões do Android, que precisam continuar funcionando. Quem usa gestos tem a tela toda. */
    val semBotoes: Area,
)

fun medidasDaTela(contexto: Context, janelas: WindowManager): Medidas {
    if (Build.VERSION.SDK_INT < 30) return medidasAntigas(contexto, janelas)
    val medida = janelas.maximumWindowMetrics
    val tela = medida.bounds.comoArea()
    val barras = medida.windowInsets.getInsetsIgnoringVisibility(Type.systemBars() or Type.displayCutout())
    val navegacao = medida.windowInsets.getInsetsIgnoringVisibility(Type.navigationBars())
    val tocavel = medida.windowInsets.getInsetsIgnoringVisibility(Type.tappableElement())
    return Medidas(
        tela,
        livre = Area(tela.esquerda + barras.left, tela.topo + barras.top, tela.direita - barras.right, tela.base - barras.bottom),
        semBotoes = Area(tela.esquerda + min(navegacao.left, tocavel.left), tela.topo, tela.direita - min(navegacao.right, tocavel.right), tela.base - min(navegacao.bottom, tocavel.bottom)),
    )
}

/** Até o Android 10 não há uma função para isso; o tamanho das barras vem dos recursos do sistema. */
@Suppress("DEPRECATION")
@SuppressLint("DiscouragedApi", "InternalInsetResource")
private fun medidasAntigas(contexto: Context, janelas: WindowManager): Medidas {
    fun recurso(nome: String) = contexto.resources.run { getIdentifier(nome, "dimen", "android").let { if (it == 0) 0 else getDimensionPixelSize(it) } }
    val visor = janelas.defaultDisplay
    val inteira = Point().also(visor::getRealSize)
    val sobra = Point().also(visor::getSize)
    val tela = Area(0, 0, inteira.x, inteira.y)
    val semBotoes = when {
        sobra.y < inteira.y -> tela.copy(base = inteira.y - min(recurso("navigation_bar_height"), inteira.y - sobra.y))
        sobra.x == inteira.x -> tela
        visor.rotation == Surface.ROTATION_270 -> tela.copy(esquerda = min(recurso("navigation_bar_width"), inteira.x - sobra.x))
        else -> tela.copy(direita = inteira.x - min(recurso("navigation_bar_width"), inteira.x - sobra.x))
    }
    return Medidas(tela, livre = semBotoes.copy(topo = recurso("status_bar_height")), semBotoes)
}

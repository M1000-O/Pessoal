package com.inglesnatela.app.flutuante

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/** Para que lado o texto está encostado. */
enum class Lado { ESQUERDA, MEIO, DIREITA }

/** Quanto espaço um texto ocupa em cada tamanho de letra. */
interface Medida {
    /** Escrito em uma linha só. */
    fun largura(letra: Float): Float
    /** Quebrado em linhas dentro de [largura]. */
    fun altura(letra: Float, largura: Int): Int
}

/** O lugar e o tamanho de uma tradução; [cortado] quando nem na menor letra ela cabe inteira. */
data class Encaixe(val area: Area, val letra: Float, val lado: Lado, val cortado: Boolean)

/**
 * Encaixa a tradução em cima do texto original, que ocupa [letras] com o tamanho [letra]. O português é mais
 * comprido que o inglês: primeiro a caixa cresce para os lados, depois a letra encolhe um pouco, depois a caixa
 * desce, e só então a letra encolhe até o mínimo legível. [espaco] é o botão ou a linha em que o texto está;
 * [livre] é até onde não há nada desenhado.
 */
fun encaixar(letras: Area, letra: Float, espaco: Area, livre: Area, medida: Medida): Encaixe {
    val lado = ladoDe(letras, espaco)
    val maximo = larguraMaxima(letras, livre, lado)
    // A leitura da imagem fica rente às letras; um quinto de letra a mais de altura não invade nada.
    val natural = letras.altura + (letra / 5).toInt()
    // Uma linha que cresceu só o necessário fica melhor que uma caixa que vai até a borda.
    val precisa = ceil(medida.largura(letra)).toInt() + SOBRA
    val largo = if (medida.altura(letra, letras.largura) <= natural) letras.largura else precisa.coerceIn(letras.largura, maximo)
    val embaixo = max(livre.base, letras.base) - letras.topo

    fun caixa(tamanho: Float, altura: Int, cortado: Boolean) = Encaixe(comLargura(letras, largo, lado).let { it.copy(base = it.topo + max(altura, letras.altura)) }, tamanho, lado, cortado)
    fun tentar(menor: Float, altura: Int): Encaixe? {
        val tamanho = maiorQueCabe(letra, letra * menor) { medida.altura(it, largo) <= altura } ?: return null
        return caixa(tamanho, min(medida.altura(tamanho, largo), altura), false)
    }
    return tentar(POUCO_MENOR, natural) ?: tentar(POUCO_MENOR, max(embaixo, natural)) ?: tentar(MINIMO, natural) ?: tentar(MINIMO, max(embaixo, natural))
        ?: caixa(letra * MINIMO, letras.altura, true)
}

/** O maior tamanho entre [menor] e [maior] que passa em [cabe], ou nada se nem o menor passa. */
private fun maiorQueCabe(maior: Float, menor: Float, cabe: (Float) -> Boolean): Float? {
    if (cabe(maior)) return maior
    if (!cabe(menor)) return null
    var bom = menor
    var ruim = maior
    repeat(6) { val meio = (bom + ruim) / 2; if (cabe(meio)) bom = meio else ruim = meio }
    return bom
}

/** No meio de um botão, ou encostado em um dos lados da linha. */
private fun ladoDe(letras: Area, espaco: Area): Lado {
    val antes = letras.esquerda - espaco.esquerda
    val depois = espaco.direita - letras.direita
    val folga = espaco.largura / 20
    return when {
        antes + depois <= folga -> Lado.ESQUERDA
        abs(antes - depois) <= folga && antes > folga -> Lado.MEIO
        antes > folga * 2 && depois < antes / 4 -> Lado.DIREITA
        else -> Lado.ESQUERDA
    }
}

private fun larguraMaxima(letras: Area, livre: Area, lado: Lado): Int {
    val esquerda = max(0, letras.esquerda - livre.esquerda)
    val direita = max(0, livre.direita - letras.direita)
    return letras.largura + when (lado) { Lado.ESQUERDA -> direita; Lado.DIREITA -> esquerda; Lado.MEIO -> 2 * min(esquerda, direita) }
}

private fun comLargura(letras: Area, largura: Int, lado: Lado): Area {
    val mais = largura - letras.largura
    return when (lado) {
        Lado.ESQUERDA -> letras.copy(direita = letras.direita + mais)
        Lado.DIREITA -> letras.copy(esquerda = letras.esquerda - mais)
        Lado.MEIO -> letras.copy(esquerda = letras.esquerda - mais / 2, direita = letras.esquerda - mais / 2 + largura)
    }
}

private const val SOBRA = 2
private const val POUCO_MENOR = 0.8f
private const val MINIMO = 0.6f

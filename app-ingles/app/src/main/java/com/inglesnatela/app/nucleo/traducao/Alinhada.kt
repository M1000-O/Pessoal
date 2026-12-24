package com.inglesnatela.app.nucleo.traducao

import com.inglesnatela.app.nucleo.texto.TipoDeToken
import com.inglesnatela.app.nucleo.texto.tokenizar

/**
 * Uma frase traduzida com a ligação entre as palavras dos dois lados.
 *
 * [chances] tem uma linha para cada pedaço da tradução, com a chance de ele ter vindo de cada pedaço do original.
 */
class Alinhada(
    val original: String,
    val traducao: String,
    private val pedacosDoOriginal: List<IntRange>,
    private val pedacosDaTraducao: List<IntRange>,
    private val chances: FloatArray,
) {
    /** Onde está cada palavra. "vi-o" conta como duas, porque cada parte vem de uma palavra do inglês. */
    private fun palavras(t: String) = tokenizar(t).filter { it.tipo == TipoDeToken.PALAVRA || it.tipo == TipoDeToken.NUMERO }.flatMap { token ->
        Regex("[^-‐‑]+").findAll(token.texto).map { token.inicio + it.range.first..token.inicio + it.range.last }
    }

    private val doOriginal = palavras(original)
    private val daTraducao = palavras(traducao)

    /** [i][j]: quanto a palavra i da tradução veio da palavra j do original. */
    private val ligacao: List<FloatArray> = daTraducao.map { t ->
        val linhas = pedacosDaTraducao.indices.filter { toca(pedacosDaTraducao[it], t) }
        FloatArray(doOriginal.size) { j ->
            val colunas = pedacosDoOriginal.indices.filter { toca(pedacosDoOriginal[it], doOriginal[j]) }
            linhas.sumOf { l -> colunas.sumOf { c -> chances.getOrElse(l * pedacosDoOriginal.size + c) { 0f }.toDouble() } }.toFloat() / maxOf(1, linhas.size)
        }
    }

    /** Um pedaço da tradução. [certa] é falso quando ele combina mais com outra palavra do original. */
    class Ligada(val texto: String, val certa: Boolean)

    /** As palavras da tradução que vieram do trecho [inicio, fim) do original, ou nulo se nenhuma veio dele. */
    fun traducaoDe(inicio: Int, fim: Int): String? = traducaoDe(listOf(inicio until fim))

    fun traducaoDe(trechos: List<IntRange>): String? = ligada(trechos)?.texto

    fun ligada(trechosDoOriginal: List<IntRange>): Ligada? {
        val pedidas = doOriginal.indices.filter { i -> trechosDoOriginal.any { toca(doOriginal[i], it) } }.toSet()
        if (pedidas.isEmpty() || daTraducao.isEmpty()) return null
        val certas = daTraducao.indices.filter { i -> ligacao[i].withIndex().maxByOrNull { it.value }?.index in pedidas }
        val suas = certas.ifEmpty { listOfNotNull(daTraducao.indices.maxByOrNull { i -> forca(i, pedidas) }?.takeIf { forca(it, pedidas) >= MINIMO }) }
        if (suas.isEmpty()) return null
        // Palavras vizinhas saem como estão na frase; as separadas, com reticências no meio.
        val trechos = ArrayList<IntRange>()
        for (i in suas) {
            val ultimo = trechos.lastOrNull()
            if (ultimo != null && ultimo.last == i - 1) trechos[trechos.lastIndex] = ultimo.first..i else trechos += i..i
        }
        return Ligada(trechos.joinToString(" … ") { traducao.substring(daTraducao[it.first].first, daTraducao[it.last].last + 1) }, certas.isNotEmpty())
    }

    private fun forca(i: Int, pedidas: Set<Int>) = pedidas.sumOf { ligacao[i][it].toDouble() }

    private companion object {
        const val MINIMO = 0.25

        fun toca(a: IntRange, b: IntRange) = !a.isEmpty() && !b.isEmpty() && a.first <= b.last && b.first <= a.last
    }
}

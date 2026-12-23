package com.inglesnatela.app.nucleo.idioma

import com.inglesnatela.app.nucleo.Lingua
import com.inglesnatela.app.nucleo.texto.TipoDeToken
import com.inglesnatela.app.nucleo.texto.tokenizar

/**
 * Diz se um texto está em inglês, em português ou em nenhum dos dois.
 *
 * Soma o quanto cada palavra é usada em seis línguas. Espanhol, francês, alemão e
 * italiano entram só para não serem confundidos; nome próprio e palavra igual nas duas
 * línguas ("Netflix", "status") dão empate e ficam como OUTRA, ou seja, sem tradução.
 */
class DetectorDeIdioma(private val frequencias: Frequencias) {

    fun detectar(texto: String): Lingua = decidir(pontuar(texto), SEM_BONUS, FOLGA)

    /** Para texto que o dono digitou: só pode ser uma das duas. Sem nenhuma pista, vale [senao]. */
    fun entreInglesEPortugues(texto: String, senao: Lingua): Lingua {
        val p = pontuar(texto)
        return when {
            p.palavras == 0 || p.soma[EN] == p.soma[PT] -> senao
            p.soma[EN] > p.soma[PT] -> Lingua.EN
            else -> Lingua.PT
        }
    }

    /**
     * Decide todos os textos de uma tela juntos. Um botão "No" sozinho poderia ser
     * inglês, português ou espanhol; vale a língua que domina o resto da tela.
     */
    fun detectarTela(textos: List<String>): List<Lingua> {
        val pontos = textos.map(::pontuar)
        val votos = FloatArray(Frequencias.LINGUAS)
        for (p in pontos) if (p.palavras > 0) {
            val melhor = p.soma.indices.maxBy { p.soma[it] + INICIAL[it] }
            votos[melhor] += minOf(p.palavras, 10).toFloat()
        }
        val total = votos.sum().coerceAtLeast(1f)
        val bonus = FloatArray(Frequencias.LINGUAS) { BONUS_DA_TELA * votos[it] / total }
        return pontos.map { decidir(it, bonus, FOLGA_NA_TELA) }
    }

    private class Pontos(val soma: FloatArray, val palavras: Int)

    private fun pontuar(texto: String): Pontos {
        val soma = FloatArray(Frequencias.LINGUAS)
        var palavras = 0
        for (token in tokenizar(texto)) {
            if (token.tipo == TipoDeToken.OUTRO && (token.texto[0] == '¿' || token.texto[0] == '¡')) soma[ES] += 3f
            if (token.tipo != TipoDeToken.PALAVRA) continue
            for (parte in partes(token.texto)) {
                val linha = frequencias.linha(parte)
                if (linha >= 0) {
                    for (l in soma.indices) soma[l] += maxOf(frequencias.valor(linha, l), FALTA)
                } else {
                    val pista = pistaDeLetras(parte)
                    if (pista < 0) continue
                    soma[pista] += 1.5f
                }
                palavras++
            }
        }
        return Pontos(soma, palavras)
    }

    /** "guarda-chuva" conta como duas palavras quando a composta não está na lista. */
    private fun partes(palavra: String): List<String> =
        if ('-' in palavra && frequencias.linha(palavra) < 0) palavra.split('-') else listOf(palavra)

    private fun pistaDeLetras(palavra: String): Int {
        val p = palavra.lowercase()
        return when {
            p.any { it in "ãõ" } || p.endsWith("ção") || p.endsWith("ções") -> PT
            'ñ' in p || p.endsWith("ción") -> ES
            p.any { it in "ßäöü" } -> DE
            p.any { it in "âêôç" } || "lh" in p || "nh" in p -> PT
            p.endsWith("ing") || p.endsWith("ness") || p.endsWith("tion") || "ght" in p || p.startsWith("wh") -> EN
            p.matches(Regex("k{3,}|(rs){2,}")) -> PT
            else -> -1
        }
    }

    private fun decidir(p: Pontos, bonus: FloatArray, folga: Float): Lingua {
        if (p.palavras == 0) return Lingua.OUTRA
        val nota = FloatArray(p.soma.size) { p.soma[it] + INICIAL[it] + bonus[it] }
        val melhor = nota.indices.maxBy { nota[it] }
        val rival = nota.indices.filter { it == EN || it == PT }.first { it != melhor }
        return when {
            melhor > PT || nota[melhor] - nota[rival] < folga -> Lingua.OUTRA
            melhor == EN -> Lingua.EN
            else -> Lingua.PT
        }
    }

    private companion object {
        const val EN = Frequencias.EN
        const val PT = Frequencias.PT
        const val ES = 2
        const val DE = 4

        /** Nota de uma palavra que a língua não conhece. */
        const val FALTA = 1.5f
        const val FOLGA = 0.5f
        const val FOLGA_NA_TELA = 0.15f
        const val BONUS_DA_TELA = 1.5f
        val SEM_BONUS = FloatArray(Frequencias.LINGUAS)

        /** No empate com línguas parecidas, o dono do app lê inglês e português. */
        val INICIAL = floatArrayOf(0.4f, 0.4f, 0f, 0f, 0f, 0f)
    }
}

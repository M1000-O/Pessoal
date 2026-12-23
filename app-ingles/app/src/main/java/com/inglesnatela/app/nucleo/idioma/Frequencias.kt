package com.inglesnatela.app.nucleo.idioma

import java.nio.ByteBuffer
import java.util.Locale

/**
 * Quanto cada palavra é usada em inglês, português e quatro línguas parecidas.
 *
 * A medida é a escala Zipf: 7 é "the", 5 é comum, 3 é rara, 0 é desconhecida. As
 * palavras são guardadas só pela impressão digital de 32 bits (dados/fontes/frequencia.py).
 */
class Frequencias(dados: ByteBuffer) {
    private val impressoes: IntArray
    private val colunas: Array<ByteArray>

    init {
        val b = dados.slice()
        impressoes = IntArray(b.getInt())
        colunas = Array(b.getInt()) { ByteArray(impressoes.size) }
        require(colunas.size == LINGUAS && b.remaining() == impressoes.size * (4 + LINGUAS)) { "arquivo de frequências incompleto" }
        b.asIntBuffer().get(impressoes)
        b.position(b.position() + impressoes.size * 4)
        for (coluna in colunas) b.get(coluna)
    }

    /** Uso da palavra em inglês ([EN]) ou português ([PT]), sem ligar para maiúsculas. */
    fun zipf(palavra: String, coluna: Int): Float {
        val linha = linha(palavra)
        return if (linha < 0) 0f else valor(linha, coluna)
    }

    /** Posição da palavra nas listas, ou -1 se nenhuma língua a conhece. */
    internal fun linha(palavra: String): Int {
        val linha = impressoes.binarySearch(impressao(palavra.lowercase(Locale.ROOT).replace('’', '\'')))
        return if (linha < 0) -1 else linha
    }

    internal fun valor(linha: Int, coluna: Int): Float = (colunas[coluna][linha].toInt() and 0xFF) / 30f

    companion object {
        const val EN = 0
        const val PT = 1

        /** Inglês, português, espanhol, francês, alemão e italiano. */
        const val LINGUAS = 6

        private fun impressao(palavra: String): Int {
            var h = 0x811C9DC5.toInt()
            for (b in palavra.toByteArray()) h = (h xor (b.toInt() and 0xFF)) * 0x01000193
            return h
        }
    }
}

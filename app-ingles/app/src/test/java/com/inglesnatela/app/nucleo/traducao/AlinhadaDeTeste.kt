package com.inglesnatela.app.nucleo.traducao

object AlinhadaDeTeste {
    /** Monta a frase ligando cada pedaço da tradução a um pedaço do original, pelos índices em [de]. */
    fun montar(original: String, traducao: String, de: List<Int>): Alinhada {
        val lado = palavras(original)
        val outro = palavras(traducao)
        check(outro.size == de.size) { "\"$traducao\" tem ${outro.size} pedaços, não ${de.size}" }
        val chances = FloatArray(lado.size * outro.size)
        de.forEachIndexed { t, s -> if (s >= 0) chances[t * lado.size + s] = 0.9f }
        return Alinhada(original, traducao, lado, outro, chances)
    }

    private fun palavras(t: String) = Regex("[^ .!-]+").findAll(t).map { it.range }.toList()
}

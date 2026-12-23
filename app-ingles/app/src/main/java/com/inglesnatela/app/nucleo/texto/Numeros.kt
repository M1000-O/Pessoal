package com.inglesnatela.app.nucleo.texto

import com.inglesnatela.app.nucleo.Lingua

/**
 * Escreve um número do jeito da outra língua: 1,234.5 em inglês é 1.234,5 em português.
 * Hora, data, versão e ano voltam iguais.
 */
fun numeroPara(lingua: Lingua, numero: String): String {
    if (lingua == Lingua.PT) {
        ABREVIADO.matchEntire(numero)?.let { return trocarSinais(it.groupValues[1]) + " " + ORDENS.getValue(it.groupValues[2].uppercase()) }
    }
    val (milhar, decimal) = if (lingua == Lingua.PT) MILHAR_EN to DECIMAL_EN else MILHAR_PT to DECIMAL_PT
    return if (milhar.matches(numero) || decimal.matches(numero)) trocarSinais(numero) else numero
}

/**
 * O tradutor às vezes escreve o número pela metade ("$1,299.99" vira "$1,299,99"). Troca
 * só quando os algarismos são os mesmos, sem inventar valor.
 */
fun acertarNumeros(original: String, traduzido: String, para: Lingua = Lingua.PT): String {
    val milhar = if (para == Lingua.PT) MILHAR_EN else MILHAR_PT
    var saida = traduzido
    for (token in tokenizar(original)) {
        if (token.tipo != TipoDeToken.NUMERO || !milhar.matches(token.texto)) continue
        val certo = numeroPara(para, token.texto)
        val algarismos = certo.filter(Char::isDigit)
        saida = NUMERO.replace(saida) { if (it.value.filter(Char::isDigit) == algarismos) certo else it.value }
    }
    return saida
}

private val MILHAR_EN = Regex("\\d{1,3}(?:,\\d{3})+(?:\\.\\d+)?")
private val MILHAR_PT = Regex("\\d{1,3}(?:\\.\\d{3})+(?:,\\d+)?")
private val DECIMAL_EN = Regex("\\d+\\.\\d+")
private val DECIMAL_PT = Regex("\\d+,\\d+")
private val ABREVIADO = Regex("(\\d+(?:\\.\\d+)?)([KkMB])")
private val ORDENS = mapOf("K" to "mil", "M" to "mi", "B" to "bi")
private val NUMERO = Regex("\\d[\\d.,]*\\d")

private fun trocarSinais(n: String) = buildString { for (c in n) append(if (c == '.') ',' else if (c == ',') '.' else c) }

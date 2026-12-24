package com.inglesnatela.app.nucleo.pronuncia

internal val UNIDADES = "zero one two three four five six seven eight nine ten eleven twelve thirteen fourteen fifteen sixteen seventeen eighteen nineteen".split(' ')
internal val DEZENAS = "x x twenty thirty forty fifty sixty seventy eighty ninety".split(' ')
internal val ORDENS = listOf("billion" to 1_000_000_000L, "million" to 1_000_000L, "thousand" to 1_000L)
private val ORDINAIS = mapOf("one" to "first", "two" to "second", "three" to "third", "five" to "fifth", "eight" to "eighth", "nine" to "ninth", "twelve" to "twelfth")

/** "first" para "one", "twentieth" para "twenty". */
internal fun ordinal(palavra: String) = ORDINAIS[palavra] ?: if (palavra.endsWith("y")) palavra.dropLast(1) + "ieth" else palavra + "th"

/** Como se lê um número em inglês: "2026" é "twenty twenty six". Devolve nulo se não for um número que se lê assim. */
fun numeroEmIngles(numero: String): String? {
    val n = numero.lowercase()
    HORA.matchEntire(n)?.let { m ->
        val (h, min, turno) = m.destructured
        if (h.toInt() > 24 || min.toInt() > 59) return null
        val minutos = when {
            min == "00" -> if (turno.isEmpty()) "o'clock" else ""
            min[0] == '0' -> "oh " + UNIDADES[min.toInt()]
            else -> inteiro(min.toLong())
        }
        return listOf(inteiro(h.toLong()), minutos, turno).filter { it.isNotEmpty() }.joinToString(" ")
    }
    TURNO.matchEntire(n)?.let { m -> return inteiro(m.groupValues[1].toLong()) + " " + m.groupValues[2] }
    ORDINAL.matchEntire(n)?.let { m ->
        val palavras = inteiro(m.groupValues[1].toLong()).split(' ')
        return (palavras.dropLast(1) + ordinal(palavras.last())).joinToString(" ")
    }
    if (!NUMERO.matches(n)) return null
    val limpo = n.replace(",", "")
    val (parte, decimais) = limpo.substringBefore('.') to limpo.substringAfter('.', "")
    val valor = parte.toLongOrNull()?.takeIf { it < 1_000_000_000_000 } ?: return null
    val lido = when {
        parte.length > 1 && parte[0] == '0' -> parte.map { UNIDADES[it - '0'] }.joinToString(" ")
        ',' !in n && decimais.isEmpty() && (valor in 1100..1999 || valor in 2010..2099) -> ano(valor.toInt())
        else -> inteiro(valor)
    }
    return if (decimais.isEmpty()) lido else lido + " point " + decimais.map { UNIDADES[it - '0'] }.joinToString(" ")
}

private val HORA = Regex("(\\d{1,2}):(\\d{2})(am|pm|)")
private val TURNO = Regex("(\\d{1,2})(am|pm)")
private val ORDINAL = Regex("(\\d{1,9})(?:st|nd|rd|th)")
private val NUMERO = Regex("(?:\\d{1,3}(?:,\\d{3})+|\\d+)(?:\\.\\d+)?")

private fun ano(valor: Int): String {
    val fim = when (val resto = valor % 100) {
        0 -> "hundred"
        in 1..9 -> "oh " + UNIDADES[resto]
        else -> inteiro(resto.toLong())
    }
    return inteiro(valor / 100L) + " " + fim
}

private fun inteiro(valor: Long): String {
    if (valor < 20) return UNIDADES[valor.toInt()]
    if (valor < 100) return DEZENAS[(valor / 10).toInt()] + if (valor % 10 == 0L) "" else " " + UNIDADES[(valor % 10).toInt()]
    val (nome, ordem) = ORDENS.firstOrNull { valor >= it.second } ?: ("hundred" to 100L)
    return inteiro(valor / ordem) + " " + nome + if (valor % ordem == 0L) "" else " " + inteiro(valor % ordem)
}

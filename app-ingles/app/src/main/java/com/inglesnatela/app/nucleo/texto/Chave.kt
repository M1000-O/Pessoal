package com.inglesnatela.app.nucleo.texto

import java.text.Normalizer
import java.util.Locale

/**
 * Forma de procurar: minúsculas, sem acento, com aspas, hífens e espaços de um tipo só.
 * É assim que "voce" acha "você". O dados/chave.py faz a mesma conta ao montar o dicionário.
 */
fun chave(texto: String): String {
    val aberto = Normalizer.normalize(texto.lowercase(Locale.ROOT), Normalizer.Form.NFD)
    val saida = StringBuilder(aberto.length)
    for (c in aberto) {
        when {
            Character.getType(c) == Character.NON_SPACING_MARK.toInt() -> {}
            c.isWhitespace() || c == '\u00A0' || c == '\u202F' || c == '\u2007' -> if (saida.isNotEmpty() && saida.last() != ' ') saida.append(' ')
            c in "’‘ʼ`´′" -> saida.append('\'')
            c in "“”„«»″" -> saida.append('"')
            c in "‐‑‒–−" -> saida.append('-')
            else -> saida.append(c)
        }
    }
    return saida.trimEnd().toString()
}

/** A chave de uma frase inteira, sem pontuação: "Yes, I do." e "yes i do" são a mesma. Igual à de dados/chave.py. */
fun chaveDeFrase(texto: String): String = chave(chave(texto).map { if (it in ".,!?;:…\"()") ' ' else it }.joinToString(""))

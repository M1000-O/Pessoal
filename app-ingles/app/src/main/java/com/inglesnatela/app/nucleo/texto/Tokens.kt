package com.inglesnatela.app.nucleo.texto

/** O que é cada pedaço de um texto. MENCAO vale para @pessoa e #assunto. */
enum class TipoDeToken { PALAVRA, NUMERO, LINK, MENCAO, EMOJI, OUTRO }

data class Token(val texto: String, val inicio: Int, val fim: Int, val tipo: TipoDeToken)

/**
 * Separa o texto em palavras, números, links e sinais. Espaços não viram token; as
 * posições permitem remontar o texto original.
 */
fun tokenizar(texto: String): List<Token> {
    val tokens = ArrayList<Token>()
    var i = 0
    while (i < texto.length) {
        if (texto[i].isWhitespace() || texto[i] == '\u00A0') {
            i++
            continue
        }
        val (fim, tipo) = ler(texto, i)
        tokens += Token(texto.substring(i, fim), i, fim, tipo)
        i = fim
    }
    return tokens
}

private const val FIM_DE_DOMINIO = "com|org|net|br|pt|io|dev|app|gov|edu|co|uk|ai|tv|info|gg|fm|xyz|site|online|blog"
private const val RESTO_DO_LINK = "[^\\s<>\"“”]"
private val LINK = Regex(
    "(?:https?://|www\\.)$RESTO_DO_LINK+" +
        "|[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)+" +
        "|(?:[A-Za-z0-9-]+\\.)+(?:$FIM_DE_DOMINIO)(?![\\p{L}\\p{N}])(?:/$RESTO_DO_LINK*)?" +
        "|(?:[A-Za-z0-9-]+\\.)+[a-z]{2,}/$RESTO_DO_LINK+",
)
private val MENCAO = Regex("[@#][\\p{N}_.]*[\\p{L}_][\\p{L}\\p{M}\\p{N}_.]*")

private fun ler(t: String, i: Int): Pair<Int, TipoDeToken> {
    val c = t[i]
    if (c == '@' || c == '#') {
        MENCAO.matchAt(t, i)?.let { return semPontoFinal(t, i, i + it.value.length) to TipoDeToken.MENCAO }
    }
    if (c < '\u0080' && c.isLetterOrDigit()) {
        LINK.matchAt(t, i)?.let { return semPontoFinal(t, i, i + it.value.length) to TipoDeToken.LINK }
    }
    val emoji = fimDoEmoji(t, i)
    if (emoji > i) return emoji to TipoDeToken.EMOJI
    if (c.isDigit()) return fimDoNumero(t, i) to TipoDeToken.NUMERO
    for (moeda in MOEDAS) if (t.startsWith(moeda, i)) return i + moeda.length to TipoDeToken.OUTRO
    if (c.isLetter()) return fimDaPalavra(t, i) to TipoDeToken.PALAVRA
    var fim = i + Character.charCount(t.codePointAt(i))
    while (fim < t.length && t[fim] == c && !c.isSurrogate()) fim++
    return fim to TipoDeToken.OUTRO
}

private val MOEDAS = listOf("R$", "US$", "U$")

/** O ponto, a vírgula ou o parêntese colado no fim de um link é da frase, não do link. */
private fun semPontoFinal(t: String, inicio: Int, fim: Int): Int {
    var f = fim
    while (f > inicio + 1 && (t[f - 1] in ".,;:!?'’…]}" || t[f - 1] == ')' && t.indexOf('(', inicio).let { it < 0 || it >= f })) f--
    return f
}

private fun fimDoNumero(t: String, i: Int): Int {
    var f = i
    while (f < t.length) {
        if (t[f].isLetterOrDigit()) f++
        else if (t[f] in ".,:/" && f + 1 < t.length && t[f + 1].isDigit()) f += 2
        else break
    }
    return f
}

private fun fimDaPalavra(t: String, i: Int): Int {
    fun letra(p: Int) = p < t.length && (t[p].isLetterOrDigit() || Character.getType(t[p]) == Character.NON_SPACING_MARK.toInt())
    var f = i
    var parte = i
    while (true) {
        while (letra(f)) f++
        if (f + 1 >= t.length || !letra(f + 1)) return f
        val junta = when (t[f]) {
            '\'', '’', '-', '‐', '‑' -> true
            // "e.g", "a.m", "U.S": só letras soltas separadas por ponto.
            '.' -> f - parte == 1 && !letra(f + 2)
            else -> false
        }
        if (!junta) return f
        parte = f + 1
        f = parte
    }
}

/** Onde termina o emoji que começa em [i], ou [i] se ali não há emoji. */
private fun fimDoEmoji(t: String, i: Int): Int {
    var f = i
    var bandeira = false
    while (f < t.length) {
        val c = t.codePointAt(f)
        val n = Character.charCount(c)
        val seguinte = if (f + n < t.length) t.codePointAt(f + n) else 0
        val regional = c in 0x1F1E6..0x1F1FF
        val eh = regional || c in 0x1F000..0x1FAFF || c in 0x2600..0x27BF || c in 0x231A..0x23FF || c in 0x2B05..0x2B55 ||
            (seguinte == 0xFE0F && c !in 0x30..0x39) || (seguinte == 0xFE0F && f + n + 1 < t.length && t[f + n + 1] == '\u20E3') || seguinte == 0x20E3
        if (!eh) return f
        f += n
        if (regional && !bandeira && seguinte in 0x1F1E6..0x1F1FF) {
            f += Character.charCount(seguinte)
            bandeira = true
        }
        // Tom de pele, variação, teclado e bandeiras especiais continuam o mesmo emoji.
        while (f < t.length) {
            val extra = t.codePointAt(f)
            if (extra == 0xFE0F || extra == 0x20E3 || extra in 0x1F3FB..0x1F3FF || extra in 0xE0020..0xE007F) f += Character.charCount(extra) else break
        }
        if (f < t.length && t[f] == '\u200D') f++ else return f
    }
    return f
}

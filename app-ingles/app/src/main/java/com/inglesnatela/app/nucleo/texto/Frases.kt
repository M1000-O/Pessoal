package com.inglesnatela.app.nucleo.texto

data class Frase(val texto: String, val inicio: Int, val fim: Int)

/**
 * Separa um texto em frases para o tradutor, que trabalha uma por vez. O espaço entre
 * elas fica de fora e pode ser recuperado pelas posições.
 */
fun separarFrases(texto: String): List<Frase> {
    val frases = ArrayList<Frase>()
    fun guardar(de: Int, ate: Int) {
        var a = de
        var b = ate
        while (a < b && texto[a].isWhitespace()) a++
        while (b > a && texto[b - 1].isWhitespace()) b--
        if (a < b) frases += Frase(texto.substring(a, b), a, b)
    }
    var inicio = 0
    var i = 0
    while (i < texto.length) {
        val c = texto[i]
        if (c == '\n' || c == '\r') {
            guardar(inicio, i)
            inicio = ++i
        } else if (c in FIM_DE_FRASE) {
            var fim = i + 1
            while (fim < texto.length && texto[fim] in FIM_DE_FRASE) fim++
            while (fim < texto.length && texto[fim] in FECHAMENTO) fim++
            if (terminaEm(texto, inicio, i, fim)) {
                guardar(inicio, fim)
                inicio = fim
            }
            i = fim
        } else {
            i++
        }
    }
    guardar(inicio, texto.length)
    return frases
}

private const val FIM_DE_FRASE = ".!?…"
private const val FECHAMENTO = "\"'”’»)]"
private const val ABERTURA = "\"'“‘«([¿¡-–—"

private fun terminaEm(t: String, inicio: Int, ponto: Int, fim: Int): Boolean {
    var p = fim
    while (p < t.length && t[p].isWhitespace()) p++
    if (p == t.length) return true
    if (p == fim) return false
    var seguinte = p
    while (seguinte < t.length && t[seguinte] in ABERTURA) seguinte++
    if (seguinte < t.length && t[seguinte].isLowerCase()) return false
    // Só o ponto simples pode ser de abreviação.
    if (t[ponto] != '.' || fim - ponto > 1) return true
    val palavra = t.substring(maxOf(inicio, t.lastIndexOfAny(charArrayOf(' ', '\n', '\u00A0', '(', '"', '“'), ponto - 1) + 1), ponto)
    return !ehAbreviacao(palavra, t.getOrNull(seguinte)?.isDigit() == true)
}

private fun ehAbreviacao(palavra: String, antesDeNumero: Boolean): Boolean {
    if (palavra.length == 1 && palavra[0].isUpperCase() && palavra != "I") return true
    if (palavra.contains('.') && palavra.split('.').all { it.length == 1 }) return true
    val p = palavra.lowercase()
    return p in ABREVIACOES || (antesDeNumero && p in ANTES_DE_NUMERO)
}

private val ABREVIACOES = (
    "mr mrs ms dr sens reps gens det insp supt atty messrs prof sr jr st rev fr hon gen col maj capt lt sgt cpl adm gov sen rep pres vs etc inc ltd co corp dept est approx " +
        "sra srta dra profa eng adv av al pça des exmo exma ilmo ilma sto sta cia ltda obs ex pág págs tel cel jan feb mar apr jun jul aug sep sept oct nov dec " +
        "fev abr mai ago set out dez"
    ).split(' ').toSet()
private val ANTES_DE_NUMERO = setOf("no", "nº", "n°", "p", "pp", "fig", "vol", "art", "cap", "sec")

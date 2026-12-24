package com.inglesnatela.app.nucleo.pronuncia

import com.inglesnatela.app.nucleo.texto.TipoDeToken
import com.inglesnatela.app.nucleo.texto.chave
import com.inglesnatela.app.nucleo.texto.tokenizar

/**
 * Escreve a pronúncia com as letras que um brasileiro já sabe ler: "looking" é "lúkin".
 *
 * O acento marca só a sílaba forte. "ii" e "uu" são sons longos ("sheep" é "chiip", "ship" é
 * "chip"); "â" é o som de "cup"; "th" é o de "think".
 */
fun somBrasileiro(ipa: String, sotaque: Sotaque = Sotaque.AMERICANO): String = escrever(lerIpa(ipa), sotaque)

private fun escrever(sons: List<Fonema>, sotaque: Sotaque, fraca: Boolean = false): String {
    val umaSilaba = sons.count { it.vogal } == 1
    val partes = sons.indices.map { i -> if (sons[i].vogal) vogal(sons, i, umaSilaba, fraca) else "" }.toMutableList()
    for (i in sons.indices) if (!sons[i].vogal) partes[i] = consoante(sons, i, partes, sotaque)
    return partes.joinToString("")
}

private val LETRAS = mapOf(
    "aɪ" to ("ái" to "ai"), "aʊ" to ("áu" to "au"), "eɪ" to ("êi" to "ei"), "eː" to ("êi" to "ei"), "oʊ" to ("ôu" to "ou"), "əʊ" to ("ôu" to "ou"), "ɔɪ" to ("ói" to "oi"),
    "ɪə" to ("ía" to "ia"), "iə" to ("ía" to "ia"), "eə" to ("éa" to "ea"), "ɛə" to ("éa" to "ea"), "ʊə" to ("úa" to "ua"),
    "ɑ" to ("á" to "a"), "ɑː" to ("á" to "a"), "a" to ("á" to "a"), "ɔ" to ("ó" to "o"), "ɔː" to ("ó" to "o"), "ɒ" to ("ó" to "o"), "o" to ("ô" to "o"), "oː" to ("ô" to "o"),
    "æ" to ("é" to "e"), "ɛ" to ("é" to "e"), "e" to ("é" to "e"), "ʌ" to ("â" to "a"), "ə" to ("â" to "a"), "ɐ" to ("â" to "a"),
    "ɝ" to ("âr" to "ar"), "ɜː" to ("â" to "a"), "ɜ" to ("â" to "a"),
    "ɪ" to ("í" to "i"), "i" to ("í" to "i"), "iː" to ("í" to "i"), "ʊ" to ("ú" to "u"), "u" to ("ú" to "u"), "uː" to ("ú" to "u"),
)

private fun vogal(sons: List<Fonema>, i: Int, umaSilaba: Boolean, fraca: Boolean): String {
    val v = sons[i]
    val (comAcento, semAcento) = LETRAS.getValue(v.som)
    val depois = sons.getOrNull(i + 1)
    if (v.som == "ə") {
        if (depois == null) return "a"
        // "people" é "píipol": o "l" que fecha a sílaba escurece a vogal.
        if (!v.forte && depois.som == "l" && sons.getOrNull(i + 2)?.vogal != true) return "o"
    }
    if (!v.forte || fraca) return semAcento
    val longa = eLongo(sons, i, I_LONGO) || eLongo(sons, i, U_LONGO) && sons.getOrNull(i - 1)?.som != "j"
    // Palavra de uma sílaba só não precisa de acento no "i" e no "u".
    val base = if (umaSilaba && semAcento.length == 1 && semAcento in "iu") semAcento else comAcento
    return if (longa) base + semAcento else base
}

private val CONSOANTES_ESCRITAS = mapOf("θ" to "th", "ð" to "d", "ʃ" to "ch", "ʒ" to "j", "tʃ" to "tch", "dʒ" to "dj", "ɹ" to "r", "ɾ" to "r", "w" to "u", "j" to "i", "x" to "h", "ɡ" to "g")

private fun consoante(sons: List<Fonema>, i: Int, partes: List<String>, sotaque: Sotaque): String {
    val antes = sons.getOrNull(i - 1)
    val depois = sons.getOrNull(i + 1)
    val letraAntes = partes.getOrNull(i - 1)?.lastOrNull()
    val letraDepois = depois?.let { if (it.vogal) partes[i + 1].first() else CONSOANTES_ESCRITAS[it.som]?.first() }
    return when (sons[i].som) {
        "ɡ" -> if (letraDepois != null && letraDepois in "eéêií") "gu" else "g"
        "s" -> if (letraAntes != null && letraAntes in LETRAS_DE_VOGAL && letraDepois != null && letraDepois in LETRAS_DE_VOGAL) "ss" else "s"
        "ŋ" -> if (depois?.som in setOf("k", "ɡ") || antes?.som == "ɪ" && antes.fraca) "n" else "ng"
        "t" -> if (sotaque == Sotaque.AMERICANO && tVibra(sons, i)) (if (antes!!.som == "ɹ" || antes.som == "ɝ") "d" else "r") else "t"
        else -> CONSOANTES_ESCRITAS[sons[i].som] ?: sons[i].som
    }
}

private const val LETRAS_DE_VOGAL = "aeiouáéíóúâêô"

/** Palavras que perdem a força dentro da frase: "tu", "ov", "end". No fim da frase elas voltam a ser fortes. */
private val FRACAS = (
    "a an the and or but of to for from at as in by if is are was were am be been do does did has have had can could will would shall should must " +
        "he she we you they me him her us them my your his our their it its that than some so"
    ).split(' ').toSet() - "they"

/**
 * A frase inteira no jeito de ler do brasileiro: "I'm looking forward to it" é "áim lúkin fóruard tu it".
 * [ipaDe] recebe a palavra em minúsculas e devolve a pronúncia. Palavra sem pronúncia fica como está; se nenhuma tem, volta vazio.
 */
fun somDaFrase(texto: String, sotaque: Sotaque, ipaDe: (String) -> String?): String {
    val tokens = tokenizar(texto)
    val ultima = tokens.indexOfLast { it.tipo == TipoDeToken.PALAVRA || it.tipo == TipoDeToken.NUMERO }
    var achou = false
    fun sons(palavra: String): List<Fonema>? = ipaDe(palavra)?.let(::lerIpa)?.takeIf { it.isNotEmpty() }

    fun palavra(t: String, seguinte: String?, forte: Boolean): String? {
        val c = chave(t)
        if (c == "the") return if (seguinte != null && sons(seguinte)?.first()?.vogal == true) "di" else "da"
        if (c == "a") return "a"
        sons(c)?.let { return escrever(it, sotaque, fraca = c in FRACAS && !forte) }
        if (c.endsWith("'s") || c.endsWith("s'")) sons(c.dropLast(2) + if (c.endsWith("s'")) "s" else "")?.let { base ->
            return escrever(base, sotaque) + if (c.endsWith("s'")) "" else when (base.last().som) {
                "p", "t", "k", "f", "θ" -> "s"
                "s", "z", "ʃ", "ʒ", "tʃ", "dʒ" -> "iz"
                else -> "z"
            }
        }
        if ('-' in c) {
            val partes = c.split('-').map { p -> sons(p)?.let { escrever(it, sotaque) } ?: p }
            if (partes != c.split('-')) return partes.joinToString("-")
        }
        return null
    }

    val saida = StringBuilder()
    var fim = 0
    var moeda: String? = null
    for ((i, t) in tokens.withIndex()) {
        saida.append(texto, fim, t.inicio)
        fim = t.fim
        val depois = tokens.getOrNull(i + 1)
        when {
            t.tipo == TipoDeToken.PALAVRA -> {
                val som = palavra(t.texto, depois?.takeIf { it.tipo == TipoDeToken.PALAVRA }?.let { chave(it.texto) }, forte = i == ultima)
                if (som != null) achou = true
                saida.append(som ?: t.texto)
            }
            t.tipo == TipoDeToken.NUMERO -> {
                val lido = moeda?.let { dinheiroEmIngles(t.texto, it) } ?: numeroEmIngles(t.texto)
                moeda = null
                val partes = lido?.split(" ")?.map { palavra(it, null, forte = false) ?: it }
                if (partes != null) achou = true
                saida.append(partes?.joinToString(" ") ?: t.texto)
            }
            t.texto in MOEDAS && depois?.tipo == TipoDeToken.NUMERO && depois.inicio == t.fim -> moeda = MOEDAS[t.texto]
            t.texto == "%" -> saida.append(' ').append(palavra("percent", null, true) ?: "percent")
            else -> saida.append(t.texto)
        }
    }
    return if (achou) saida.append(texto, fim, texto.length).toString() else ""
}

/** "$20.50" é "twenty dollars and fifty cents". */
private fun dinheiroEmIngles(valor: String, moeda: String): String? {
    val inteiro = valor.substringBefore('.')
    val centavos = valor.substringAfter('.', "").takeIf { it.length == 2 }
    val nome = if (inteiro == "1") moeda.dropLast(1) else moeda
    if (centavos == null) return numeroEmIngles(valor)?.let { "$it $nome" }
    val fim = if (centavos == "00") "" else " and ${numeroEmIngles(centavos.trimStart('0'))} " + if (moeda == "pounds") "pence" else "cents"
    return numeroEmIngles(inteiro)?.let { "$it $nome$fim" }
}

internal val MOEDAS = mapOf("$" to "dollars", "US$" to "dollars", "£" to "pounds", "€" to "euros")

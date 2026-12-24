package com.inglesnatela.app.nucleo.pronuncia

/** Um conselho curto de pronúncia para quem fala português. */
data class Dica(val titulo: String, val texto: String)

private const val MAXIMO = 3

/** Os até três pontos em que um brasileiro mais erra nesta palavra, do mais importante ao menos. */
fun dicasDeSom(palavra: String, ipa: String, sotaque: Sotaque = Sotaque.AMERICANO): List<Dica> {
    val sons = lerIpa(ipa)
    if (sons.isEmpty()) return emptyList()
    val p = palavra.lowercase()
    val som = somBrasileiro(ipa, sotaque)
    val primeiro = sons.first()
    val ultimo = sons.last()
    fun tem(vararg s: String) = sons.any { it.som in s }
    fun forte(vararg s: String) = sons.any { it.som in s && it.forca > 0 }
    /** O som [s] seguido de "i", que no Brasil viraria "tchi" ou "dji". */
    fun antesDeI(s: String) = sons.indices.any { i -> sons[i].som == s && sons.getOrNull(i + 1)?.som in SONS_DE_I && !(sotaque == Sotaque.AMERICANO && tVibra(sons, i)) }

    val dicas = ArrayList<Dica>()
    fun dar(quando: Boolean, titulo: String, texto: () -> String) {
        if (quando && dicas.size < MAXIMO) dicas += Dica(titulo, texto())
    }
    dar(tem("θ"), "TH soprado") { "Ponta da língua entre os dentes e um sopro. Não é “t” nem “f”." }
    dar(tem("ð"), "TH com voz") { "Ponta da língua entre os dentes, vibrando. Não é um “d” comum." }
    fimEmEd(p, sons)?.let { fim -> dar(true, "-ed no fim") { "Aqui o “-ed” soa como “$fim”: “$som”." } }
    for (letra in letrasMudas(p, sons)) dar(true, "$letra mudo") { "O “${letra.lowercase()}” não é falado: “$som”." }
    dar(primeiro.som == "s" && sons.getOrNull(1)?.let { !it.vogal && it.som !in setOf("w", "j") } == true, "S no começo") { "Comece direto no “s”, sem colocar “i” antes: “$som”." }
    dar(sons.indices.any { sons[it].som == "ɹ" && sons.getOrNull(it + 1)?.vogal == true }, "R inglês") { "Enrole a língua para trás sem encostar em nada, como o R do interior em “porta”." }
    dar(primeiro.som == "h", "H soprado") { "Um sopro de ar, como o R de “rato”." }
    dar(antesDeI("t"), "T antes de I") { "Continua sendo “t”: não vira “tchi”." }
    dar(antesDeI("d"), "D antes de I") { "Continua sendo “d”: não vira “dji”." }
    dar(forte("æ"), "A de “cat”") { "Abra bem a boca: fica entre o “é” e o “á”." }
    dar(sons.indices.any { sons[it].som == "ɪ" && sons[it].forca > 0 && sons.getOrNull(it + 1)?.som != "ɹ" }, "I curto") { "Rápido e relaxado, entre o “i” e o “ê”." }
    dar(sons.indices.any { sons[it].forca > 0 && eLongo(sons, it, I_LONGO) }, "I longo") { "Estique o “i”, com os lábios num sorriso." }
    dar(forte("ʊ"), "U curto") { "Rápido e relaxado, entre o “u” e o “ô”." }
    dar(sons.indices.any { sons[it].forca > 0 && eLongo(sons, it, U_LONGO) }, "U longo") { "Estique o “u”, com os lábios em bico." }
    dar(forte("ɝ", "ɜː"), "“ir” de “bird”") { if (sotaque == Sotaque.AMERICANO) "Um “â” com a língua já enrolada no R." else "Um “â” longo, sem R." }
    dar(sons.any { it.som in setOf("ʌ", "ə") && it.forte }, "U de “cup”") { "Um “â” curto, como o primeiro “a” de “cama”." }
    dar(ultimo.som in FIM_SECO, "Fim seco") { "Pare no último som, sem colocar “i” no fim: “$som”." }
    dar(ultimo.som == "m", "M no fim") { "Feche os lábios no fim da palavra." }
    dar(ultimo.som == "n", "N no fim") { "Encoste a língua atrás dos dentes no fim." }
    dar(ultimo.som == "ŋ", "NG no fim") { "O som sai pelo nariz, sem falar o “g”." }
    dar(ultimo.som == "l", "L no fim") { "A ponta da língua sobe: não vira “u”." }
    return dicas
}

private val SONS_DE_I = setOf("i", "iː", "ɪ", "iə", "ɪə")
private val FIM_SECO = setOf("p", "b", "t", "d", "k", "ɡ", "f", "v", "tʃ", "dʒ")

/** Como soa o "-ed" do passado, ou nulo se a palavra não é um passado ("red", "need", "hundred"). */
private fun fimEmEd(p: String, sons: List<Fonema>): String? {
    if (p.length < 4 || !p.endsWith("ed") || p.endsWith("eed") || sons.size < 3) return null
    val (antepenultimo, penultimo, ultimo) = sons.takeLast(3)
    return when {
        ultimo.som == "t" -> "t"
        ultimo.som != "d" -> null
        penultimo.som in setOf("ɪ", "ə") && penultimo.fraca -> if (antepenultimo.som == "t" || antepenultimo.som == "d") "id" else null
        penultimo.som == "ɛ" -> null
        else -> "d"
    }
}

private class Muda(val letra: String, val escrita: Regex, vararg val sons: String, val noComeco: Boolean = false)

/** Escrita em que a letra costuma ser muda; só vale se o som dela não aparece na pronúncia. */
private val MUDAS = listOf(
    Muda("K", Regex("^kn"), "k", noComeco = true), Muda("W", Regex("^(wr|who)|swor|answer"), "w"), Muda("H", Regex("^h"), "h", noComeco = true),
    Muda("G", Regex("^gn|gn(s|ed|ing|er|ers|ment)?$"), "ɡ"), Muda("P", Regex("^p[sn]|eipt"), "p", noComeco = true), Muda("L", Regex("ould|al[kfvm]|olk"), "l"),
    Muda("T", Regex("st(en|le|ling|m)|ften"), "t"), Muda("B", Regex("mb(s|ed|ing|er|ers)?$|bt"), "b"), Muda("S", Regex("isl"), "s", "z"), Muda("N", Regex("mn(s)?$"), "n"),
)

private fun letrasMudas(p: String, sons: List<Fonema>) = MUDAS.filter { m ->
    m.escrita.containsMatchIn(p) && (if (m.noComeco) sons.first().som !in m.sons else sons.none { it.som in m.sons })
}.map { it.letra }

package com.inglesnatela.app.nucleo.pronuncia

import com.inglesnatela.app.nucleo.texto.TipoDeToken
import com.inglesnatela.app.nucleo.texto.chave
import com.inglesnatela.app.nucleo.texto.tokenizar
import java.math.BigDecimal

/** Uma palavra do texto que a pessoa leu: se saiu [certa] e, quando não, o que foi [ouvida] no lugar. */
data class PalavraFalada(val texto: String, val certa: Boolean, val ouvida: String?)

/**
 * Compara o texto com o que o aparelho ouviu e marca palavra por palavra. Vale a hipótese com mais acertos.
 *
 * O reconhecedor escreve o mesmo som de vários jeitos ("2" e "two", "I'm" e "I am", "their" e "there"), então
 * o que se compara é o som. [somDe] é a pronúncia no dicionário, para achar outras palavras de som igual.
 */
fun compararFala(alvo: String, hipoteses: List<String>, somDe: (String) -> String? = { null }): List<PalavraFalada> {
    val palavras = palavrasFaladas(alvo)
    val esperado = unidades(palavras)
    return hipoteses.filter { it.isNotBlank() }.map { comparar(palavras, esperado, unidades(palavrasFaladas(it)), somDe) }
        .maxByOrNull { r -> r.count { it.certa } }
        ?: palavras.map { PalavraFalada(it.texto, false, null) }
}

/** O texto em palavras de um jeito só: "I'm" vira "i am", "2" e "two" viram "2", "colour" vira "color". */
internal fun palavrasPorExtenso(texto: String): List<String> = unidades(palavrasFaladas(texto)).map { grafia(it.som) }

private class Palavra(val texto: String, val partes: List<String>)

/** Um pedaço do som, com as palavras do texto que ele cobre: "twenty five" é uma unidade só, "25". */
private class Unidade(val som: String, val palavras: IntRange)

private fun palavrasFaladas(texto: String): List<Palavra> {
    val tokens = tokenizar(texto)
    val palavras = ArrayList<Palavra>()
    for ((i, t) in tokens.withIndex()) {
        val antes = tokens.getOrNull(i - 1)?.takeIf { it.fim == t.inicio }?.texto
        val depois = tokens.getOrNull(i + 1)?.takeIf { it.inicio == t.fim }?.texto
        when {
            t.tipo == TipoDeToken.PALAVRA -> palavras += Palavra(t.texto, abrir(chave(t.texto)))
            t.texto == "&" -> palavras += Palavra(t.texto, listOf("and"))
            t.tipo == TipoDeToken.NUMERO -> {
                val moeda = antes?.takeIf { it in MOEDAS }
                val porCento = if (depois == "%") "%" else ""
                palavras += Palavra(moeda.orEmpty() + t.texto + porCento, abrirNumero(t.texto) + listOfNotNull(moeda?.let(MOEDAS::getValue), "percent".takeIf { porCento.isNotEmpty() }))
            }
        }
    }
    return palavras
}

private val INTEIRAS = mapOf(
    "can't" to "can not", "cannot" to "can not", "won't" to "will not", "shan't" to "shall not", "let's" to "let us", "y'all" to "you all", "gonna" to "going to", "wanna" to "want to",
    "gotta" to "got to", "gimme" to "give me", "lemme" to "let me", "kinda" to "kind of", "sorta" to "sort of", "dunno" to "do not know", "cause" to "because", "'cause" to "because",
    "cuz" to "because", "'em" to "them", "ok" to "okay", "mr" to "mister", "mrs" to "missus", "dr" to "doctor", "vs" to "versus", "o'clock" to "oclock", "til" to "until", "'til" to "until",
)
private val FIM_DE_CONTRACAO = mapOf("'re" to "are", "'ve" to "have", "'ll" to "will", "'m" to "am", "'d" to "'d", "'s" to "'s")

private fun abrir(c: String): List<String> {
    INTEIRAS[c]?.let { return it.split(' ') }
    if ('-' in c) return c.split('-').filter { it.isNotEmpty() }.flatMap(::abrir)
    if (c.endsWith("n't")) return listOf(c.dropLast(3), "not")
    for ((fim, palavra) in FIM_DE_CONTRACAO) if (c.length > fim.length && c.endsWith(fim)) return listOf(c.dropLast(fim.length), palavra)
    return listOf(c.replace(".", "").trim('\''))
}

private fun abrirNumero(texto: String): List<String> {
    val n = texto.lowercase().replace(",", "")
    Regex("(\\d{1,2}):(\\d{2})(am|pm)?").matchEntire(n)?.let { m ->
        val (h, min, turno) = m.destructured
        return listOf(h) + (if (min == "00") if (turno.isEmpty()) listOf("oclock") else emptyList() else listOf(min)) + listOf(turno).filter { it.isNotEmpty() }
    }
    Regex("(\\d+)(am|pm)").matchEntire(n)?.let { return listOf(it.groupValues[1], it.groupValues[2]) }
    return listOf(n)
}

// Números: tudo vira algarismo, e os vizinhos se juntam ("nineteen ninety nine" é "1999", "ten thirty" é "1030").

private val VALOR = buildMap {
    UNIDADES.forEachIndexed { i, n -> put(n, i) }
    DEZENAS.forEachIndexed { i, n -> if (i >= 2) put(n, i * 10) }
}
private val VALOR_ORDINAL = VALOR.entries.associate { (palavra, n) -> ordinal(palavra) to n }
private val ORDEM = ORDENS.toMap()

private fun unidades(palavras: List<Palavra>): List<Unidade> {
    val partes = palavras.flatMapIndexed { i, p -> p.partes.map { it to i } }
    val sons = partes.map { it.first }
    val saida = ArrayList<Unidade>()
    var i = 0
    while (i < sons.size) {
        var fim = i
        val junto = StringBuilder()
        while (true) {
            val (texto, depois) = lerNumero(sons, fim, continua = fim > i) ?: break
            junto.append(texto)
            fim = depois
            if (texto.endsWith("º")) break
        }
        if (fim == i) junto.append(sons[fim++])
        saida += Unidade(junto.toString(), partes[i].second..partes[fim - 1].second)
        i = fim
    }
    return saida
}

/** Lê um número por extenso ou em algarismos a partir de [i]; devolve os algarismos e onde ele acaba. */
private fun lerNumero(s: List<String>, i: Int, continua: Boolean): Pair<String, Int>? {
    val p = s.getOrNull(i) ?: return null
    Regex("(\\d+)(?:st|nd|rd|th)").matchEntire(p)?.let { return it.groupValues[1] + "º" to i + 1 }
    if (continua && (p == "oh" || p == "o") && s.getOrNull(i + 1) in VALOR) return "0" to i + 1
    var j = i
    var total = 0L
    var atual = 0L
    // O que veio por último diz se a próxima palavra continua o número ou começa outro.
    var ultimo = ' '
    if (Regex("\\d+(\\.\\d+)?").matches(p)) {
        val ordem = ORDEM[s.getOrNull(i + 1)] ?: return p to i + 1
        return BigDecimal(p).multiply(BigDecimal(ordem)).stripTrailingZeros().toPlainString() to i + 2
    }
    if (p == "a" && (s.getOrNull(i + 1) == "hundred" || s.getOrNull(i + 1) in ORDEM)) {
        atual = 1
        ultimo = 'u'
        j++
    }
    while (j < s.size) {
        val w = s[j]
        val v = VALOR[w]
        val ordinal = VALOR_ORDINAL[w]
        when {
            v != null && v < 20 && (ultimo in " cm" || ultimo == 'd' && v in 1..9) -> { atual += v; ultimo = 'u' }
            v != null && v >= 20 && ultimo in " cm" -> { atual += v; ultimo = 'd' }
            w == "hundred" && ultimo in "ud" -> { atual *= 100; ultimo = 'c' }
            w in ORDEM && atual > 0 -> { total += atual * ORDEM.getValue(w); atual = 0; ultimo = 'm' }
            w == "and" && ultimo in "cm" && (s.getOrNull(j + 1) in VALOR || s.getOrNull(j + 1) in VALOR_ORDINAL) -> {}
            ordinal != null && (ultimo in " cm" || ultimo == 'd' && ordinal in 1..9) -> return "${total + atual + ordinal}º" to j + 1
            else -> break
        }
        j++
    }
    if (ultimo == ' ') return null
    val inteiro = (total + atual).toString()
    if (s.getOrNull(j) != "point" || (VALOR[s.getOrNull(j + 1)] ?: 99) > 9) return inteiro to j
    var k = j + 1
    val decimais = StringBuilder()
    while ((VALOR[s.getOrNull(k)] ?: 99) <= 9) decimais.append(VALOR[s[k++]])
    val ordem = ORDEM[s.getOrNull(k)] ?: return "$inteiro.$decimais" to k
    return BigDecimal("$inteiro.$decimais").multiply(BigDecimal(ordem)).stripTrailingZeros().toPlainString() to k + 1
}

// Sons iguais

private val MESMO_SOM: Map<String, Int> = (
    "to too 2|for four fore 4|won 1|ate 8|their there|your you're|its it's|here hear|know no|new knew|right write rite|by buy bye|see sea|son sun|our hour|wait weight|week weak|meet meat|" +
        "read red|piece peace|would wood|wear where ware|whether weather|which witch|through threw|than then|one's once|be bee|been bean|blue blew|break brake|cell sell|cent sent scent|deer dear|" +
        "die dye|eye i|fair fare|find fined|flour flower|great grate|hair hare|heal heel|hi high|him hymn|hole whole|mail male|made maid|main mane|night knight|not knot|nose knows|or oar|pair pear pare|" +
        "passed past|plane plain|pray prey|principal principle|rain reign|road rode|role roll|sail sale|scene seen|side sighed|site sight cite|so sew sow|some sum|stairs stares|steal steel|tail tale|" +
        "tied tide|waist waste|way weigh|we're were|who's whose|board bored|allowed aloud|ant aunt|bear bare|beat beet|course coarse|guessed guest|heard herd|idle idol|jeans genes|lead led|loan lone|" +
        "missed mist|morning mourning|muscle mussel|none nun|patience patients|poor pour|root route|sole soul|story storey|tea tee|toe tow|toes tows|war wore|warn worn|gray grey|tire tyre|check cheque"
    ).split('|').flatMapIndexed { i, grupo -> grupo.split(' ').map { it to i } }.toMap()

/** Duas palavras que, faladas juntas, soam como uma só. */
private val JUNTAS = mapOf("they are" to "their", "you are" to "your", "it 's" to "its", "who 's" to "whose", "we are" to "were", "let us" to "lets")

/** "colour" e "color", "realise" e "realize", "theatre" e "theater". */
private fun grafia(p: String) = p.replace(Regex("our(?=(ite|ites|s|ed|ing|ful|hood|hoods|al|er|ers)?$)"), "or").replace(Regex("is(?=(e|es|ed|ing|ation|ations)$)"), "iz").replace(Regex("tre(?=s?$)"), "ter")

private fun mesmoSom(a: String, b: String, somDe: (String) -> String?): Boolean {
    if (a == b || MESMO_SOM[a].let { it != null && it == MESMO_SOM[b] } || grafia(a) == grafia(b)) return true
    for ((x, y) in listOf(a to b, b to a)) if (x == "'d" && y in setOf("would", "had", "did") || x == "'s" && y in setOf("is", "has", "does", "us")) return true
    val sons = variantes(somDe(a)).toSet()
    return sons.isNotEmpty() && variantes(somDe(b)).any { it in sons }
}

private fun variantes(ipa: String?) = ipa?.split(',')?.map { v -> v.filterNot { it in "/[]ˈˌ. " } }?.filter { it.isNotEmpty() }.orEmpty()

private fun juntas(a: String, b: String, uma: String, somDe: (String) -> String?) =
    a + b.trimStart('\'') == uma || JUNTAS["$a $b"]?.let { mesmoSom(it, uma, somDe) } == true

/** Alinha o esperado com o ouvido pelo menor número de trocas e diz quais palavras bateram. */
private fun comparar(palavras: List<Palavra>, esperado: List<Unidade>, ouvido: List<Unidade>, somDe: (String) -> String?): List<PalavraFalada> {
    val n = esperado.size
    val m = ouvido.size
    val custo = Array(n + 1) { IntArray(m + 1) { Int.MAX_VALUE / 2 } }
    // De onde veio cada casa: quantas unidades de cada lado foram usadas.
    val passo = Array(n + 1) { arrayOfNulls<Pair<Int, Int>>(m + 1) }
    custo[0][0] = 0
    for (i in 0..n) for (j in 0..m) {
        fun ir(di: Int, dj: Int, preco: Int) {
            if (i + di <= n && j + dj <= m && custo[i][j] + preco < custo[i + di][j + dj]) {
                custo[i + di][j + dj] = custo[i][j] + preco
                passo[i + di][j + dj] = di to dj
            }
        }
        if (i < n && j < m) ir(1, 1, if (mesmoSom(esperado[i].som, ouvido[j].som, somDe)) 0 else 1)
        if (i + 1 < n && j < m && juntas(esperado[i].som, esperado[i + 1].som, ouvido[j].som, somDe)) ir(2, 1, 0)
        if (i < n && j + 1 < m && juntas(ouvido[j].som, ouvido[j + 1].som, esperado[i].som, somDe)) ir(1, 2, 0)
        ir(1, 0, 1)
        ir(0, 1, 1)
    }
    val certas = BooleanArray(palavras.size) { true }
    val ouvidas = Array(palavras.size) { ArrayList<String>() }
    var i = n
    var j = m
    while (i > 0 || j > 0) {
        val (di, dj) = passo[i][j]!!
        val bateu = di > 0 && dj > 0 && custo[i][j] == custo[i - di][j - dj]
        for (u in i - di until i) for (p in esperado[u].palavras) {
            if (!bateu) certas[p] = false
            for (o in j - 1 downTo j - dj) ouvidas[p].add(0, numeroEmIngles(ouvido[o].som) ?: ouvido[o].som)
        }
        i -= di
        j -= dj
    }
    return palavras.indices.map { PalavraFalada(palavras[it].texto, certas[it], if (certas[it]) null else ouvidas[it].joinToString(" ").ifEmpty { null }) }
}

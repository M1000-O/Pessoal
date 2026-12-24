package com.inglesnatela.app.nucleo.dicionario

import com.inglesnatela.app.nucleo.Lingua
import com.inglesnatela.app.nucleo.pronuncia.Sotaque
import com.inglesnatela.app.nucleo.tabelas.ArquivoDeTabelas
import com.inglesnatela.app.nucleo.tabelas.Tabela
import com.inglesnatela.app.nucleo.texto.TipoDeToken
import com.inglesnatela.app.nucleo.texto.Token
import com.inglesnatela.app.nucleo.texto.chave
import com.inglesnatela.app.nucleo.texto.chaveDeFrase
import com.inglesnatela.app.nucleo.texto.tokenizar
import com.inglesnatela.app.nucleo.traducao.FrasesProntas
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.abs

/** Uma linha da lista que aparece enquanto se digita. */
data class Sugestao(val palavra: String, val lingua: Lingua, val resumo: String)

/** Uma expressão do dicionário achada numa frase: [indices] diz quais tokens são dela. */
class ExpressaoCasada(val nome: String, val indices: List<Int>)

/** O dicionário inglês e português. O que há em cada tabela está explicado em dados/formato.py. */
class Dicionario(arquivo: ArquivoDeTabelas) : FrasesProntas {
    private class Lado(arquivo: ArquivoDeTabelas, sigla: String) {
        val palavras = arquivo.tabela(sigla)
        val expressoes = arquivo.tabela("expr_$sigla")
        val memoria = arquivo.tabela("memoria_$sigla")
        val lidas = Lembranca<String, List<Entrada>>(400)
        val nomes = Lembranca<String, List<Pair<String, List<String>>>>(200)
    }

    private val lados = mapOf(Lingua.EN to Lado(arquivo, "en"), Lingua.PT to Lado(arquivo, "pt"))
    private val sugestoes = arquivo.tabela("sugestoes")
    private val frases = arquivo.tabela("frases")
    private val niveis = arquivo.tabela("niveis")

    /**
     * Os verbetes de uma palavra ou expressão, escrita de qualquer jeito: sem acento, no
     * passado, no plural ou com outra palavra no meio ("turned it down").
     */
    fun verbete(palavra: String, lingua: Lingua): List<Verbete> {
        val limpa = palavra.trim()
        val c = chave(limpa)
        var achadas = entradas(c, lingua)
        if (achadas.isEmpty() && c.endsWith("'s")) achadas = entradas(c.dropLast(2), lingua)
        if (achadas.isEmpty() && ' ' in c) {
            val tokens = tokenizar(limpa)
            expressoesNaFrase(tokens, lingua).firstOrNull { it.indices.first() == 0 && it.indices.last() == tokens.lastIndex }?.let { achadas = entradas(chave(it.nome), lingua) }
        }
        return achadas.sortedBy { diferenca(it.verbete.palavra, limpa) }.flatMap { e ->
            val origens = e.origens.groupBy({ it.palavra }, { it.tipo }).flatMap { (origem, tipos) ->
                val doMesmoJeito = entradas(chave(origem), lingua).map { it.verbete }.let { l -> l.filter { it.palavra == origem }.ifEmpty { l } }
                doMesmoJeito.map { it.copy(procurada = FormaDaPalavra(tipos.joinToString(" ou "), e.verbete.palavra)) }
            }
            if (e.soForma) origens else listOf(e.verbete) + origens
        }.distinctBy { it.palavra }
    }

    /** Palavras e expressões que começam com [inicio]; se não houver, as de escrita parecida. */
    fun sugerir(inicio: String, limite: Int): List<Sugestao> {
        val c = chave(inicio)
        if (c.isEmpty()) return emptyList()
        val exatas = lados.keys.filter { entradas(c, it).isNotEmpty() }.map { c to it }
        val outras = if (c.length <= 3) prontas(c) else peloComeco(c).ifEmpty { if (exatas.isEmpty()) parecidas(c) else emptyList() }
        return (exatas + outras).distinct().take(limite).mapNotNull { (chave, lingua) ->
            val v = verbete(chave, lingua).firstOrNull() ?: return@mapNotNull null
            val p = v.procurada
            if (p != null) Sugestao(p.palavra, lingua, "${p.tipo} de ${v.palavra}") else Sugestao(v.palavra, lingua, v.traducoes.firstOrNull()?.texto ?: v.sentidos.firstOrNull()?.definicao.orEmpty())
        }
    }

    /** As palavras em inglês de um nível, de A1 a C2, das mais usadas para as menos usadas. */
    fun doNivel(nivel: String): List<String> = niveis.buscar(nivel)?.let(::lerLinhas).orEmpty()

    fun exemplos(v: Verbete): List<Exemplo> = v.frases.mapNotNull(::frase)

    /** Pronúncia no alfabeto fonético; sem a britânica, vale a americana. */
    fun ipa(palavra: String, sotaque: Sotaque): String? {
        val c = chave(palavra)
        // "driver's" soa igual a "drivers".
        val achadas = entradas(c, Lingua.EN).ifEmpty { if ("'" in c) entradas(c.replace("'", ""), Lingua.EN) else emptyList() }
        return achadas.map { it.verbete }.sortedBy { diferenca(it.palavra, palavra) }.firstNotNullOfOrNull { v ->
            if (sotaque == Sotaque.BRITANICO) v.britanica ?: v.americana else v.americana ?: v.britanica
        }
    }

    /** A própria palavra e as palavras de que ela é uma forma, todas como [chave]. */
    fun bases(palavra: String, lingua: Lingua): Set<String> {
        val c = chave(palavra)
        return entradas(c, lingua).flatMapTo(linkedSetOf(c)) { e -> e.origens.map { chave(it.palavra) } }
    }

    /** As expressões do dicionário que aparecem na frase, mesmo com o verbo em outra forma ou com palavras no meio. */
    fun expressoesNaFrase(tokens: List<Token>, lingua: Lingua): List<ExpressaoCasada> {
        val formas = tokens.map { if (it.tipo == TipoDeToken.PALAVRA) bases(it.texto, lingua) else emptySet() }
        return tokens.indices.flatMap { i ->
            formas[i].flatMap { nomesPor(it, lingua) }.distinct().mapNotNull { (nome, partes) ->
                casar(partes, tokens, formas, i, lingua)?.let { ExpressaoCasada(nome, it) }
            }
        }
    }

    /** Uma palavra ou expressão sozinha, ou uma frase inteira já traduzida por gente. */
    override fun procurar(texto: String, de: Lingua): List<String> {
        if (texto.length > MAIOR_FRASE) return emptyList()
        val soltas = entradas(chave(texto), de).sortedBy { diferenca(it.verbete.palavra, texto) }
        if (soltas.isNotEmpty()) {
            // "Drivers" e "Saw" vão para o tradutor, que acerta o plural e o tempo.
            if (soltas.first().soForma) return emptyList()
            return soltas.flatMap { it.verbete.traducoes }.map { it.texto }.distinct().take(MAXIMO_DE_TRADUCOES)
        }
        val ids = lados.getValue(de).memoria.buscar(chaveDeFrase(texto))?.decodeToString()?.split(' ') ?: return emptyList()
        return ids.mapNotNull { frase(it.toInt()) }.mapNotNull { f ->
            val (original, traducao) = if (de == Lingua.EN) f.en to f.pt else f.pt to f.en
            if (original.trimEnd().endsWith('?') != texto.trimEnd().endsWith('?')) null
            else if (traducao.endsWith('.') && texto.trimEnd().last().let { it.isLetterOrDigit() || it == ',' }) traducao.trimEnd('.') else traducao
        }.distinct().take(MAXIMO_DE_TRADUCOES)
    }

    // --- Leitura das tabelas ---

    private fun entradas(chave: String, lingua: Lingua): List<Entrada> {
        if (chave.isEmpty()) return emptyList()
        val lado = lados.getValue(lingua)
        return lado.lidas.obter(chave) { lado.palavras.buscar(chave)?.let { lerEntradas(it.decodeToString(FREQUENCIA, it.size), lingua) } ?: emptyList() }
    }

    private fun nomesPor(palavra: String, lingua: Lingua): List<Pair<String, List<String>>> {
        val lado = lados.getValue(lingua)
        return lado.nomes.obter(palavra) { lado.expressoes.buscar(palavra)?.let(::lerLinhas)?.map { it to chave(it).split(' ') } ?: emptyList() }
    }

    private fun frase(numero: Int): Exemplo? = frases.buscar(numero.toString())?.decodeToString()?.split('\t')?.let { (en, pt) -> Exemplo(en, pt) }

    private fun lerLinhas(json: ByteArray) = Json.parseToJsonElement(json.decodeToString()).jsonArray.map { it.jsonPrimitive.content }

    /** 0 quando a escrita é a mesma, com acentos e maiúsculas. */
    private fun diferenca(noDicionario: String, procurada: String) = if (noDicionario == procurada) 0 else if (noDicionario.equals(procurada, ignoreCase = true)) 1 else 2

    // --- Sugestões ---

    private fun prontas(c: String): List<Pair<String, Lingua>> = sugestoes.buscar(c)?.let { bytes ->
        Json.parseToJsonElement(bytes.decodeToString()).jsonArray.map { par ->
            val (palavra, sigla) = par.jsonArray.map { it.jsonPrimitive.content }
            chave(palavra) to if (sigla == "en") Lingua.EN else Lingua.PT
        }
    } ?: emptyList()

    private fun peloComeco(c: String) = lados.flatMap { (lingua, lado) -> comUso(lado.palavras, c, NO_MAXIMO).map { (chave, uso) -> Triple(chave, lingua, uso) } }
        .sortedByDescending { it.third }.map { it.first to it.second }

    private fun parecidas(c: String): List<Pair<String, Lingua>> {
        if (c.length < 4) return emptyList()
        val tolera = if (c.length < 6) 1 else 2
        return lados.flatMap { (lingua, lado) ->
            comUso(lado.palavras, c.take(1), Int.MAX_VALUE).filter { abs(it.first.length - c.length) <= tolera }.map { (chave, uso) -> Triple(chave, lingua, trocas(c, chave) * 100 - uso) }
        }.filter { it.third <= tolera * 100 }.sortedBy { it.third }.map { it.first to it.second }
    }

    private fun comUso(tabela: Tabela, prefixo: String, limite: Int) = tabela.aPartirDe(prefixo, limite, FREQUENCIA).map { (chave, uso) -> chave to uso.decodeToString().toInt() }

    // --- Expressões ---

    /** Onde cada palavra da expressão está na frase, começando pelo token [inicio]; nulo se não estiver toda lá. */
    private fun casar(partes: List<String>, tokens: List<Token>, formas: List<Set<String>>, inicio: Int, lingua: Lingua): List<Int>? {
        fun palavra(j: Int) = j < tokens.size && tokens[j].tipo == TipoDeToken.PALAVRA
        fun seguir(i: Int, j: Int): List<Int>? {
            if (i == partes.size) return emptyList()
            val p = partes[i]
            if (p in LACUNAS) return (1..4).firstNotNullOfOrNull { n -> if ((j until j + n).all(::palavra)) seguir(i + 1, j + n) else null }
            if (!palavra(j)) return null
            if (p == "one's" || p == "someone's") {
                return if (chave(tokens[j].texto).let { it in POSSES || it.endsWith("'s") }) seguir(i + 1, j + 1) else null
            }
            return if (p in formas[j]) seguir(i + 1, j + 1)?.let { listOf(j) + it } else null
        }
        seguir(1, inicio + 1)?.let { return listOf(inicio) + it }
        if (lingua != Lingua.EN || partes.size != 2 || partes[1] !in PARTICULAS) return null
        // "turned the offer down": o que fica no meio é um pronome, ou a expressão termina ali.
        for (j in inicio + 2..minOf(inicio + 5, tokens.lastIndex)) {
            if (!(inicio + 1 until j).all(::palavra)) return null
            if (chave(tokens[j].texto) != partes[1]) continue
            val pronome = j == inicio + 2 && chave(tokens[inicio + 1].texto) in PRONOMES
            val acabou = !palavra(j + 1) || chave(tokens[j + 1].texto) in DEPOIS_DA_EXPRESSAO
            return if (pronome || acabou) listOf(inicio, j) else null
        }
        return null
    }

    private companion object {
        /** Os dois primeiros bytes de cada palavra dizem o quanto ela é usada. */
        const val FREQUENCIA = 2
        const val MAIOR_FRASE = 160
        const val MAXIMO_DE_TRADUCOES = 6
        const val NO_MAXIMO = 600
        val LACUNAS = setOf("someone", "somebody", "something", "alguem", "algo")
        val POSSES = "my your his her its our their".split(' ').toSet()
        val PRONOMES = "it them him her me us you this that these those one".split(' ').toSet()
        val PARTICULAS = "up down in out on off over away back through around round along apart aside by forward together across".split(' ').toSet()
        val DEPOIS_DA_EXPRESSAO = (
            "and but or so because when while if before after until since as for at in to with by today tonight now yesterday tomorrow again already please then too soon later " +
                "immediately completely every last next right"
            ).split(' ').toSet()
    }
}

/** Quantas letras trocadas, a mais, a menos ou invertidas separam as duas palavras. */
internal fun trocas(a: String, b: String): Int {
    val d = Array(a.length + 1) { i -> IntArray(b.length + 1) { j -> if (i == 0) j else if (j == 0) i else 0 } }
    for (i in 1..a.length) for (j in 1..b.length) {
        d[i][j] = minOf(d[i - 1][j] + 1, d[i][j - 1] + 1, d[i - 1][j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
        if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) d[i][j] = minOf(d[i][j], d[i - 2][j - 2] + 1)
    }
    return d[a.length][b.length]
}

/** Guarda as últimas respostas para não ler e montar de novo. */
private class Lembranca<K : Any, V : Any>(private val tamanho: Int) {
    private val mapa = object : LinkedHashMap<K, V>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>) = size > tamanho
    }

    fun obter(chave: K, fazer: () -> V): V {
        synchronized(mapa) { mapa[chave] }?.let { return it }
        return fazer().also { synchronized(mapa) { mapa[chave] = it } }
    }
}

package com.inglesnatela.app.nucleo.dicionario

import com.inglesnatela.app.nucleo.Lingua
import com.inglesnatela.app.nucleo.texto.TipoDeToken
import com.inglesnatela.app.nucleo.texto.Token
import com.inglesnatela.app.nucleo.texto.chave
import com.inglesnatela.app.nucleo.texto.separarFrases
import com.inglesnatela.app.nucleo.texto.tokenizar
import com.inglesnatela.app.nucleo.traducao.Alinhada
import com.inglesnatela.app.nucleo.traducao.Camadas
import com.inglesnatela.app.nucleo.traducao.Motor

/** O que mostrar quando a pessoa toca em uma palavra. */
data class PalavraTocada(
    /** Como está escrita na tela. */
    val palavra: String,
    /** O verbete que combina com a frase vem primeiro. */
    val verbetes: List<Verbete>,
    /** O que ela quer dizer nesta frase, ou nulo quando não há como saber. */
    val significado: String?,
    /** Como ela ficou na frase traduzida. */
    val naFrase: String?,
    val expressao: ExpressaoTocada?,
)

data class ExpressaoTocada(val nome: String, val texto: String, val sentido: String, val exemplo: String?, val verbete: Verbete?)

/** Uma linha do "Palavra por palavra". [expressao] é o nome no dicionário quando o pedaço é uma expressão. */
data class Pedaco(val texto: String, val inicio: Int, val significado: String, val expressao: String?)

/**
 * Diz o que cada palavra quer dizer na frase em que está: "saw" é "ver" em "I saw him" e "serra" em
 * "a rusty saw". Quem decide é a tradução da frase inteira, que o tradutor liga palavra a palavra.
 */
class SentidoNaFrase(private val dicionario: Dicionario, private val camadas: Camadas, private val motor: Motor) {
    @Volatile private var ultima: Frase? = null

    /** A palavra que está em [posicao] do [texto], ou nulo se ali não há palavra. */
    fun daPalavra(texto: String, posicao: Int, de: Lingua): PalavraTocada? {
        val frase = separarFrases(texto).firstOrNull { posicao in it.inicio..it.fim } ?: return null
        val aqui = posicao - frase.inicio
        val f = analisar(frase.texto, de)
        val i = f.tokens.indexOfFirst { it.tipo == TipoDeToken.PALAVRA && aqui in it.inicio until it.fim }.takeIf { it >= 0 }
            ?: f.tokens.indexOfFirst { it.tipo == TipoDeToken.PALAVRA && aqui == it.fim }.takeIf { it >= 0 } ?: return null
        val s = f.sentido(i)
        return PalavraTocada(f.tokens[i].texto, s.verbetes, s.significado, s.naFrase, f.expressoes.firstOrNull { i in it.indices }?.tocada)
    }

    /** Cada palavra ou expressão do texto com o que ela quer dizer ali. Nomes, números e sinais ficam de fora. */
    fun palavraPorPalavra(texto: String, de: Lingua): List<Pedaco> = separarFrases(texto).flatMap { frase ->
        val f = analisar(frase.texto, de)
        f.tokens.indices.mapNotNull { i ->
            val token = f.tokens[i]
            val expressao = f.expressoes.firstOrNull { i in it.indices }
            when {
                token.tipo != TipoDeToken.PALAVRA -> null
                expressao == null -> f.sentido(i).significado?.let { Pedaco(token.texto, frase.inicio + token.inicio, it, null) }
                i == expressao.indices.first() -> Pedaco(expressao.tocada.texto, frase.inicio + token.inicio, expressao.tocada.sentido, expressao.tocada.nome)
                else -> null
            }
        }
    }

    private fun analisar(frase: String, de: Lingua): Frase =
        ultima?.takeIf { it.texto == frase && it.de == de } ?: Frase(frase, de, motor.alinhar(frase, de)).also { ultima = it }

    private class Achada(val indices: List<Int>, val tocada: ExpressaoTocada)
    private class NaPalavra(val verbetes: List<Verbete>, val significado: String?, val naFrase: String?, val combina: Boolean)
    private class Encaixe(val nota: Double, val posicao: Double, val texto: String)

    /** Uma frase já traduzida, com o que se descobriu sobre as palavras dela. */
    private inner class Frase(val texto: String, val de: Lingua, private val alinhada: Alinhada?) {
        val tokens = tokenizar(texto)
        private val para = de.oposta
        private val inteira = alinhada?.let { partes(brasileira(it.traducao)) }.orEmpty()
        private val sentidos = HashMap<Int, NaPalavra>()

        val expressoes: List<Achada> by lazy {
            val usados = HashSet<Int>()
            (daLista() + doDicionario()).filter { a -> a.indices.none { it in usados } && usados.addAll(a.indices) }
        }

        @Synchronized
        fun sentido(i: Int): NaPalavra = sentidos.getOrPut(i) { descobrir(i) }

        private fun descobrir(i: Int): NaPalavra {
            val token = tokens[i]
            // No começo da frase a maiúscula não quer dizer nada: "Polish the table" é "polish".
            val escrita = if (i == 0 && dicionario.verbete(token.texto.lowercase(), de).isNotEmpty()) token.texto.lowercase() else token.texto
            val verbetes = dicionario.verbete(escrita, de)
            val ligada = alinhada?.ligada(listOf(token.inicio until token.fim))
            val trecho = ligada?.let { brasileira(it.texto) }
            val candidatas = verbetes.flatMap { v -> v.traducoes.map { v to it.texto } }
            val onde = i.toDouble() / tokens.size
            val melhor = candidatas.mapIndexedNotNull { ordem, (v, t) ->
                val noTrecho = ligada?.let { encaixe(t, partes(trecho!!)) ?: encaixe(t, partes(it.texto)) }?.let { it to it.nota + 10 }
                // Sem par na ligação, procura na frase toda, perto de onde a palavra está.
                val achado = noTrecho ?: encaixe(t, inteira, onde)?.takeIf { it.nota > 1 }?.let { it to it.nota }
                achado?.let { (e, nota) -> Triple(v, t, e) to nota - 0.05 * ordem }
            }.maxByOrNull { it.second }?.first
            if (melhor != null) {
                val (v, t, e) = melhor
                return NaPalavra(listOf(v) + (verbetes - v), t, e.texto, true)
            }
            // O dicionário não conhece este sentido: vale o que o tradutor escreveu, se for claro que veio daqui.
            val temConteudo = verbetes.isEmpty() || verbetes.first().traducoes.firstOrNull()?.classe?.temConteudo != false
            val claro = ligada != null && ligada.certa && temConteudo && partes(trecho!!).size <= 3 && chave(trecho) != chave(token.texto)
            val doTradutor = if (!claro) null else if (i == 0) trecho.replaceFirstChar(Char::lowercase) else trecho
            return NaPalavra(verbetes, doTradutor ?: candidatas.firstOrNull()?.second, trecho, false)
        }

        // --- Expressões ---

        private fun daLista(): List<Achada> = camadas.expressoes.getValue(de).simplificar(texto).expressoes.mapNotNull { e ->
            val indices = tokens.indices.filter { i -> e.palavras.any { it.first < tokens[i].fim && it.last >= tokens[i].inicio } }
            val sentido = e.sentido.split(SEPARA_SENTIDOS).firstOrNull { combina(it, indices) }
            if (indices.isEmpty() || sentido == null && !e.certa && aoPeDaLetra(indices)) return@mapNotNull null
            Achada(indices, ExpressaoTocada(e.nome, trecho(indices), sentido ?: e.sentido, e.exemplo, dicionario.verbete(e.nome, de).firstOrNull()))
        }

        private fun doDicionario(): List<Achada> = dicionario.expressoesNaFrase(tokens, de).sortedByDescending { it.indices.size }.mapNotNull { c ->
            val v = dicionario.verbete(c.nome, de).firstOrNull { it.traducoes.isNotEmpty() } ?: return@mapNotNull null
            val sentido = v.traducoes.firstOrNull { combina(it.texto, c.indices) }?.texto
            if (sentido == null && aoPeDaLetra(c.indices)) return@mapNotNull null
            val exemplo = dicionario.exemplos(v).firstOrNull()?.let { if (de == Lingua.EN) it.en else it.pt }
            Achada(c.indices, ExpressaoTocada(v.palavra, trecho(c.indices), sentido ?: v.traducoes.first().texto, exemplo, v))
        }

        /** Se [traducao] foi o que o tradutor escreveu no lugar dessas palavras. */
        private fun combina(traducao: String, indices: List<Int>): Boolean {
            val ligada = alinhada?.ligada(indices.map { tokens[it].inicio until tokens[it].fim }) ?: return false
            return encaixe(traducao, partes(brasileira(ligada.texto))) != null
        }

        /** "He turned down the road": o verbo está no seu sentido comum, então não é a expressão. */
        private fun aoPeDaLetra(indices: List<Int>) = indices.size <= 2 && sentido(indices.first()).combina

        /** "turned down", ou "turned … down" quando há outra coisa no meio. */
        private fun trecho(indices: List<Int>): String = buildString {
            for ((n, i) in indices.withIndex()) {
                if (n > 0) append(if (indices[n - 1] == i - 1) texto.substring(tokens[i - 1].fim, tokens[i].inicio) else " … ")
                append(tokens[i].texto)
            }
        }

        // --- Comparação com a tradução ---

        private fun brasileira(t: String) = if (para == Lingua.PT) camadas.brasileiro.ajustar(t, texto) else t

        /** As palavras de um texto; "vi-o" conta como duas. */
        private fun partes(t: String): List<String> = tokenizar(t).filter { it.tipo == TipoDeToken.PALAVRA || it.tipo == TipoDeToken.NUMERO }.flatMap { token: Token -> token.texto.split('-', '‐', '‑') }.filter(String::isNotEmpty)

        /**
         * Compara uma tradução do dicionário com palavras da frase traduzida: 3 se for igual, 2 se for outra
         * forma da mesma palavra ("ver" e "vi"). Com [perto], perde pontos quanto mais longe estiver dali.
         */
        private fun encaixe(traducao: String, frase: List<String>, perto: Double? = null): Encaixe? {
            var t = partes(traducao)
            if (t.size > 1) t = if (para == Lingua.PT) t.filter { it != "se" } else if (t.first() == "to") t.drop(1) else t
            if (t.isEmpty() || t.size > frase.size) return null
            return (0..frase.size - t.size).mapNotNull { i ->
                val iguais = t.indices.all { chave(t[it]) == chave(frase[i + it]) }
                if (!iguais && !t.indices.all { mesma(t[it], frase[i + it]) }) return@mapNotNull null
                val posicao = i.toDouble() / frase.size
                Encaixe((if (iguais) 3.0 else 2.0) - if (perto == null) 0.0 else 2.5 * kotlin.math.abs(posicao - perto), posicao, frase.subList(i, i + t.size).joinToString(" "))
            }.maxByOrNull { it.nota }
        }

        private fun mesma(a: String, b: String) = chave(a) == chave(b) || dicionario.bases(a, para).intersect(dicionario.bases(b, para)).isNotEmpty()
    }
    private companion object {
        /** "recusar; abaixar (o volume)" são dois sentidos. */
        val SEPARA_SENTIDOS = Regex(" *(?:\\([^)]*\\))? *[;,] *| *\\([^)]*\\)$")
    }
}

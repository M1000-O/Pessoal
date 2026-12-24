package com.inglesnatela.app.nucleo.treino

import com.inglesnatela.app.nucleo.Lingua
import com.inglesnatela.app.nucleo.dicionario.Dicionario
import com.inglesnatela.app.nucleo.texto.chave
import com.inglesnatela.app.nucleo.traducao.ExpressaoAchada
import kotlin.random.Random

/** Uma palavra ou expressão que a pessoa ainda não treinou. */
data class Novidade(val en: String, val pt: String, val frase: String?, val origem: String) {
    val chave get() = chave(en)
}

/** Escolhe palavras novas do nível da pessoa, das mais usadas para as menos usadas, e uma expressão a cada quatro. */
class Novidades(private val dicionario: Dicionario, private val expressoes: List<ExpressaoAchada>) {
    /** [jaVistas] são as [chave]s do que já foi salvo ou marcado como conhecido. */
    fun escolher(nivel: String, jaVistas: Set<String>, quantas: Int, dia: Long): List<Novidade> {
        val deExpressao = (quantas + 1) / 4
        val palavras = NIVEIS.dropWhile { it != nivel }.asSequence().flatMap { dicionario.doNivel(it) }.filter { chave(it) !in jaVistas }.mapNotNull(::palavra).take(quantas - deExpressao).toList()
        val novas = expressoes.filter { chave(it.nome) !in jaVistas }.distinctBy { chave(it.nome) }.shuffled(Random(dia)).take(deExpressao).map { Novidade(it.nome, it.sentido, it.exemplo, "expressao") }
        return palavras + novas
    }

    private fun palavra(p: String): Novidade? {
        val v = dicionario.verbete(p, Lingua.EN).firstOrNull { it.palavra == p } ?: return null
        val melhor = v.traducoes.firstOrNull() ?: return null
        // "The", "to" e "he" se aprendem nas frases, não soltos.
        if (p.length <= 3 && !melhor.classe.temConteudo) return null
        val traducoes = v.traducoes.filter { it.classe == melhor.classe && it.votos * 2 >= melhor.votos }.take(3).joinToString(", ") { it.texto }
        return Novidade(p, traducoes, dicionario.exemplos(v).firstOrNull()?.en, "nivel")
    }

    companion object {
        val NIVEIS = listOf("A1", "A2", "B1", "B2", "C1", "C2")
    }
}

package com.inglesnatela.app.nucleo.treino

import com.inglesnatela.app.nucleo.dicionario.trocas
import com.inglesnatela.app.nucleo.pronuncia.palavrasPorExtenso

enum class Correcao { CERTO, QUASE, ERRADO }

/**
 * Confere o que a pessoa escreveu em inglês. "I am" vale "I'm" e "two" vale "2"; faltar um artigo
 * ou errar uma letra é "quase". Em [esperado], "load; cargo" aceita qualquer uma das duas.
 */
fun corrigir(resposta: String, esperado: String): Correcao =
    esperado.split(Regex("\\s*;\\s*|\\s+/\\s+")).filter { it.isNotBlank() }.minOfOrNull { conferir(resposta, it) } ?: Correcao.ERRADO

private fun conferir(resposta: String, esperado: String): Correcao {
    val r = palavras(resposta)
    val e = palavras(esperado)
    return when {
        r.isEmpty() -> Correcao.ERRADO
        r == e || r.joinToString("") == e.joinToString("") -> Correcao.CERTO
        r.filter { it !in ARTIGOS } == e.filter { it !in ARTIGOS } -> Correcao.QUASE
        r.size == e.size && r.zip(e).filter { (a, b) -> a != b }.let { it.size == 1 && parecidas(it[0].first, it[0].second) } -> Correcao.QUASE
        else -> Correcao.ERRADO
    }
}

/** Erro de escrita, e não outra palavra: "lod" e "load" sim, "cat" e "car" não. */
private fun parecidas(a: String, b: String): Boolean {
    if (setOf(a, b) in CONFUNDIDAS) return true
    val erros = trocas(a, b)
    return if (a.length == b.length && b.length <= 4) false else erros == 1 && b.length >= 4 || erros == 2 && b.length >= 8
}

private fun palavras(t: String): List<String> {
    val p = palavrasPorExtenso(t.replace(SEM_APOSTROFO) { APOSTROFO.getValue(it.value.lowercase()) })
    return if (p.size > 1 && p.first() == "to") p.drop(1) else p
}

private val ARTIGOS = setOf("a", "an", "the")

/** Quem escreve rápido no celular pula o apóstrofo. "well", "were" e "its" ficam de fora: são outras palavras. */
private val APOSTROFO = "don't doesn't didn't isn't aren't wasn't weren't haven't hasn't hadn't couldn't shouldn't wouldn't can't won't i'm i've you're you've they're they've we've that's what's let's".split(' ').associateBy { it.replace("'", "") }
private val SEM_APOSTROFO = Regex("(?i)\\b(?:${APOSTROFO.keys.joinToString("|")})\\b")

/** Soam igual, e trocar uma pela outra é erro de escrita. */
private val CONFUNDIDAS = "their there|there they're|its it's|your you're|to too|then than|here hear|were where|whose who's|loose lose|weather whether|affect effect|right write|know no|buy by|new knew"
    .split('|').map { it.split(' ').toSet() }.toSet()

package com.inglesnatela.app.nucleo.treino

import kotlinx.serialization.Serializable
import kotlin.math.max
import kotlin.math.roundToInt

const val DIA = 86_400_000L

/** Uma palavra ou frase guardada para treinar. */
@Serializable
data class Salvo(
    val id: String,
    val en: String,
    val pt: String,
    /** De onde veio: "tela", "dicionario", "traducao", "nivel" ou "expressao". */
    val origem: String,
    val criadoEm: Long,
    /** A frase em que a palavra apareceu, para lembrar do sentido. */
    val frase: String? = null,
    val ef: Double = 2.5,
    val intervalo: Int = 0,
    val repeticoes: Int = 0,
    val proximo: Long = criadoEm,
    val mudadoEm: Long = criadoEm,
)

/** Os quatro botões depois de cada exercício, com a nota de cada um. */
enum class Resposta(val nome: String, val nota: Int) { ERREI("Errei", 1), DIFICIL("Difícil", 3), BOM("Bom", 4), FACIL("Fácil", 5) }

/** Repetição espaçada SM-2, igual à do painel: a cada acerto a palavra demora mais para voltar. */
fun agendar(s: Salvo, nota: Int, agora: Long): Salvo {
    if (nota < 3) return s.copy(repeticoes = 0, intervalo = 1, proximo = agora + DIA, mudadoEm = agora)
    val repeticoes = s.repeticoes + 1
    val intervalo = when (repeticoes) {
        1 -> 1
        2 -> 6
        else -> max(1, (s.intervalo * s.ef).roundToInt())
    }
    val ef = max(1.3, s.ef + (0.1 - (5 - nota) * (0.08 + (5 - nota) * 0.02)))
    return s.copy(ef = ef, intervalo = intervalo, repeticoes = repeticoes, proximo = agora + intervalo * DIA, mudadoEm = agora)
}

/** O que aparece embaixo de cada botão: "amanhã", "em 6 dias", "em 2 meses". */
fun quandoVolta(s: Salvo, resposta: Resposta): String {
    val dias = agendar(s, resposta.nota, 0).intervalo
    val meses = (dias / 30.4).roundToInt()
    return when {
        dias <= 1 -> "amanhã"
        dias < 28 -> "em $dias dias"
        meses <= 1 -> "em 1 mês"
        meses < 12 -> "em $meses meses"
        else -> (dias / 365.0).roundToInt().coerceAtLeast(1).let { if (it == 1) "em 1 ano" else "em $it anos" }
    }
}

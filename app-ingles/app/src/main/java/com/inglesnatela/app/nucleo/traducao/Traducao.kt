package com.inglesnatela.app.nucleo.traducao

import com.inglesnatela.app.nucleo.Lingua

/** De onde veio a tradução. A tela usa para dizer o quanto dá para confiar nela. */
enum class Origem { MOTOR, FRASE_PRONTA, GLOSSARIO, DICIONARIO, IGUAL }

data class Traducao(
    val original: String,
    val traduzido: String,
    val de: Lingua,
    val para: Lingua,
    val origem: Origem,
    /** Expressões explicadas no cartão. */
    val expressoes: List<ExpressaoAchada> = emptyList(),
    /** Outras traduções possíveis, quando o texto é curto demais para ter certeza. */
    val outras: List<String> = emptyList(),
)

/** Traduções feitas por gente: o dicionário e as frases que vêm nele. A primeira é a melhor. */
interface FrasesProntas {
    fun procurar(texto: String, de: Lingua): List<String>
}

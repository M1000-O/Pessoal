package com.inglesnatela.app.nucleo.traducao

/** Lê uma lista de assets/curadoria: uma entrada por linha, campos separados por " | ", comentário com "#". */
internal fun lerLista(texto: String): List<List<String>> =
    texto.lineSequence().filter { it.isNotBlank() && !it.startsWith("#") }.map { linha -> linha.split(SEPARADOR).map(String::trim) }.toList()

/** Só vale com espaço dos dois lados: "(rain|down)" é um campo só. */
private val SEPARADOR = Regex("(?<=\\s)\\|(?=\\s|$)")

internal fun String.comMaiuscula(): String = replaceFirstChar { it.uppercase() }

/** Tudo em maiúsculas, como em "LOG IN". Uma letra só ("I") não conta. */
internal fun String.tudoMaiusculo(): Boolean = count(Char::isLetter) > 1 && none(Char::isLowerCase)

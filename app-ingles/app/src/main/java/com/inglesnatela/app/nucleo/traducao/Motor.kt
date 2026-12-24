package com.inglesnatela.app.nucleo.traducao

import com.inglesnatela.app.nucleo.Lingua

/** Quem de fato traduz uma frase, sem nenhuma das correções que vêm em volta. */
interface Motor {
    /** Devolve uma tradução para cada texto, na mesma ordem. [de] é EN ou PT. */
    fun traduzir(textos: List<String>, de: Lingua): List<String>

    /** Traduz uma frase e diz de que palavra veio cada parte. Nulo se o motor não souber. */
    fun alinhar(frase: String, de: Lingua): Alinhada? = null

    /** Deixa um sentido pronto antes da primeira tradução. */
    fun preparar(de: Lingua) = Unit
}

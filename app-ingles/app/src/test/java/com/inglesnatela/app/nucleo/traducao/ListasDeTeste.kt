package com.inglesnatela.app.nucleo.traducao

import java.io.File

/** As listas de verdade, lidas da mesma pasta de onde o app as lê. */
object ListasDeTeste {
    private val assets = File(System.getProperty("pasta.do.app"), "src/main/assets")

    fun ler(nome: String): String = File(assets, nome).readText()
}

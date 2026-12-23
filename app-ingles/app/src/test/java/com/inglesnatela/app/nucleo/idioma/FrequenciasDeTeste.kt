package com.inglesnatela.app.nucleo.idioma

import org.junit.Assume.assumeTrue
import java.io.File
import java.nio.ByteBuffer

/** As listas de verdade, geradas por dados/preparar_frequencias.py. */
object FrequenciasDeTeste {
    private val arquivo = File(System.getProperty("pasta.do.app"), "src/main/assets/frequencias.bin")
    private val lidas by lazy { Frequencias(ByteBuffer.wrap(arquivo.readBytes())) }

    fun exigir(): Frequencias {
        assumeTrue("Rode dados/preparar_frequencias.py", arquivo.exists())
        return lidas
    }
}

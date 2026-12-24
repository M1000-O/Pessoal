package com.inglesnatela.app.nucleo.dicionario

import com.inglesnatela.app.nucleo.tabelas.ArquivoDeTabelas
import java.nio.ByteBuffer

/** O dicionário pequeno escrito em dados/testes/amostra.py. */
object DicionarioDeTeste {
    val dicionario by lazy { Dicionario(ArquivoDeTabelas(ByteBuffer.wrap(javaClass.getResourceAsStream("/dicionario-amostra.bin")!!.readBytes()))) }
}

package com.inglesnatela.app.nucleo.texto

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** Os mesmos casos valem para o Python (dados/testes/test_chave.py): as duas contas precisam bater. */
class ChaveTest {
    @Test fun `chave ignora acento maiuscula aspas e espacos`() {
        val casos = File(System.getProperty("pasta.do.app"), "../dados/testes/chaves.tsv").readLines()
        assertEquals(10, casos.size)
        for (linha in casos) {
            val (texto, esperado) = linha.split('\t')
            assertEquals(texto, esperado, chave(texto))
        }
    }
}

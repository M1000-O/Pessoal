package com.inglesnatela.app.nucleo.tabelas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer

class ArquivoDeTabelasTest {
    private val bytes = javaClass.getResourceAsStream("/tabelas-amostra.bin")!!.readBytes()
    private val arquivo = ArquivoDeTabelas(ByteBuffer.wrap(bytes))

    @Test fun `acha todas as chaves gravadas pelo Python`() {
        val tabela = arquivo.tabela("muitas")
        assertEquals(50_000, tabela.tamanho)
        for (i in 0 until 50_000) {
            assertEquals("valor $i", tabela.buscar("chave %06d".format(i))?.decodeToString())
        }
    }

    @Test fun `chave que nao existe devolve nulo`() {
        val tabela = arquivo.tabela("muitas")
        assertNull(tabela.buscar("chave"))
        assertNull(tabela.buscar("chave 0000005"))
        assertNull(tabela.buscar("zzz"))
        assertNull(tabela.buscar(""))
        assertNull(arquivo.tabela("vazia").buscar("a"))
    }

    @Test fun `acha chaves com acento`() {
        for (p in listOf("avó", "avô", "cão", "zebra", "água", "ação")) {
            assertEquals(p, arquivo.tabela("acentos").buscar(p)?.decodeToString())
        }
    }

    @Test fun `lista por prefixo mesmo atravessando blocos`() {
        val tabela = arquivo.tabela("muitas")
        assertEquals((2000..2999).map { "chave %06d".format(it) }, tabela.aPartirDe("chave 002", 5000).map { it.first })
        assertEquals(listOf("chave 000000", "chave 000001"), tabela.aPartirDe("chave", 2).map { it.first })
        assertEquals(listOf("chave 049999"), tabela.aPartirDe("chave 049999", 10).map { it.first })
        assertEquals(emptyList<String>(), tabela.aPartirDe("x", 10).map { it.first })
    }

    @Test fun `arquivo cortado ou de outro tipo da erro claro`() {
        val cortado = assertThrows(IllegalArgumentException::class.java) {
            ArquivoDeTabelas(ByteBuffer.wrap(bytes.copyOf(bytes.size - 1)))
        }
        assertTrue(cortado.message!!, "incompleto" in cortado.message!!)
        val outro = assertThrows(IllegalArgumentException::class.java) { ArquivoDeTabelas(ByteBuffer.wrap("PK".toByteArray())) }
        assertTrue(outro.message!!, "não é um arquivo de tabelas" in outro.message!!)
    }

    @Test fun `tabela que nao existe da erro com o nome`() {
        val erro = assertThrows(NoSuchElementException::class.java) { arquivo.tabela("nada") }
        assertTrue("nada" in erro.message!!)
    }
}

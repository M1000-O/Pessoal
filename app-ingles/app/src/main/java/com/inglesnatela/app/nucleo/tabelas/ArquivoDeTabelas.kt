package com.inglesnatela.app.nucleo.tabelas

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.Inflater

/**
 * Leitor do arquivo compacto do dicionário, gravado por dados/tabelas.py.
 *
 * O arquivo fica mapeado na memória e só o bloco que contém a chave é aberto, então
 * abrir o app não custa nada e procurar uma palavra custa cerca de 64 KB.
 */
class ArquivoDeTabelas(origem: ByteBuffer) {
    private val dados = origem.slice().order(ByteOrder.LITTLE_ENDIAN)
    private val tabelas: Map<String, Tabela>

    init {
        val b = dados.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        val marca = ByteArray(MARCA.size)
        require(b.remaining() >= MARCA.size + 12 && b.get(marca).let { marca.contentEquals(MARCA) }) {
            "não é um arquivo de tabelas"
        }
        val tamanho = b.getLong()
        require(tamanho == dados.capacity().toLong()) { "arquivo incompleto: ${dados.capacity()} de $tamanho bytes" }
        tabelas = (0 until b.getInt()).associate {
            val nome = b.texto(b.getShort().toInt() and 0xFFFF).decodeToString()
            nome to Tabela(dados, registros = b.getInt(), blocos = b.getInt(), inicioDoIndice = b.getLong().toInt(), tamanhoDoIndice = b.getInt())
        }
    }

    fun tabela(nome: String): Tabela = tabelas[nome] ?: throw NoSuchElementException("o arquivo não tem a tabela $nome")

    private companion object {
        val MARCA = "INGLES1\n".toByteArray()
    }
}

/** Uma tabela de chave e valor, em ordem crescente de chave (bytes UTF-8). */
class Tabela internal constructor(
    private val dados: ByteBuffer,
    registros: Int,
    private val blocos: Int,
    private val inicioDoIndice: Int,
    private val tamanhoDoIndice: Int,
) {
    val tamanho: Int = registros

    private class Bloco(val primeira: ByteArray, val inicio: Int, val comprimido: Int, val aberto: Int)

    private val indice: List<Bloco> by lazy {
        val b = ByteBuffer.wrap(abrir(inicioDoIndice, tamanhoDoIndice, null)).order(ByteOrder.LITTLE_ENDIAN)
        List(blocos) {
            Bloco(b.texto(b.getShort().toInt() and 0xFFFF), b.getLong().toInt(), b.getInt(), b.getInt())
        }
    }

    /** Últimos blocos abertos: palavras vizinhas e buscas repetidas não descomprimem de novo. */
    private val abertos = object : LinkedHashMap<Int, ByteArray>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<Int, ByteArray>) = size > BLOCOS_NA_MEMORIA
    }

    fun buscar(chave: String): ByteArray? {
        val procurada = chave.toByteArray()
        val bloco = blocoDe(procurada)
        if (bloco < 0) return null
        percorrer(bloco) { dadosDoBloco, inicio, fim, fimDoValor ->
            val ordem = comparar(dadosDoBloco, inicio, fim, procurada)
            if (ordem == 0) return dadosDoBloco.copyOfRange(fim + 4, fimDoValor)
            ordem < 0
        }
        return null
    }

    /** Até [limite] registros cuja chave começa com [prefixo], em ordem. De cada valor vêm só os primeiros [bytes]. */
    fun aPartirDe(prefixo: String, limite: Int, bytes: Int = Int.MAX_VALUE): List<Pair<String, ByteArray>> {
        val procurado = prefixo.toByteArray()
        val achados = ArrayList<Pair<String, ByteArray>>()
        if (blocos == 0) return achados
        for (bloco in maxOf(blocoDe(procurado), 0) until blocos) {
            var continua = true
            percorrer(bloco) { d, inicio, fim, fimDoValor ->
                if (comecaCom(d, inicio, fim, procurado)) {
                    if (achados.size < limite) achados += String(d, inicio, fim - inicio) to d.copyOfRange(fim + 4, fim + 4 + minOf(bytes, fimDoValor - fim - 4))
                    continua = achados.size < limite
                } else {
                    continua = comparar(d, inicio, fim, procurado) < 0
                }
                continua
            }
            if (!continua) break
        }
        return achados
    }

    /** O último bloco cuja primeira chave não passa de [chave], ou -1. */
    private fun blocoDe(chave: ByteArray): Int {
        var baixo = 0
        var alto = blocos - 1
        while (baixo <= alto) {
            val meio = (baixo + alto) ushr 1
            val primeira = indice[meio].primeira
            if (comparar(primeira, 0, primeira.size, chave) <= 0) baixo = meio + 1 else alto = meio - 1
        }
        return alto
    }

    /** Chama [visitar] com (bloco, início da chave, fim da chave, fim do valor) até ele devolver falso. */
    private inline fun percorrer(bloco: Int, visitar: (ByteArray, Int, Int, Int) -> Boolean) {
        val d = abertoOuAbrir(bloco)
        var p = 0
        while (p < d.size) {
            val fimDaChave = p + 2 + ((d[p].toInt() and 0xFF) or (d[p + 1].toInt() and 0xFF shl 8))
            var valor = 0
            for (i in 3 downTo 0) valor = (valor shl 8) or (d[fimDaChave + i].toInt() and 0xFF)
            val fimDoValor = fimDaChave + 4 + valor
            if (!visitar(d, p + 2, fimDaChave, fimDoValor)) return
            p = fimDoValor
        }
    }

    private fun abertoOuAbrir(bloco: Int): ByteArray = synchronized(abertos) {
        abertos.getOrPut(bloco) { indice[bloco].let { abrir(it.inicio, it.comprimido, it.aberto) } }
    }

    private fun abrir(inicio: Int, comprimido: Int, aberto: Int?): ByteArray {
        val entrada = ByteArray(comprimido)
        dados.duplicate().apply { position(inicio) }.get(entrada)
        val inflater = Inflater(true)
        try {
            inflater.setInput(entrada)
            var saida = ByteArray(aberto ?: maxOf(1024, comprimido * 6))
            var n = 0
            while (!inflater.finished()) {
                if (n == saida.size) saida = saida.copyOf(n * 2)
                val lidos = inflater.inflate(saida, n, saida.size - n)
                check(lidos > 0 || inflater.finished()) { "bloco do dicionário danificado" }
                n += lidos
            }
            return if (n == saida.size) saida else saida.copyOf(n)
        } finally {
            inflater.end()
        }
    }

    private companion object {
        const val BLOCOS_NA_MEMORIA = 24

        fun comparar(a: ByteArray, inicio: Int, fim: Int, b: ByteArray): Int {
            for (i in 0 until minOf(fim - inicio, b.size)) {
                val d = (a[inicio + i].toInt() and 0xFF) - (b[i].toInt() and 0xFF)
                if (d != 0) return d
            }
            return (fim - inicio) - b.size
        }

        fun comecaCom(a: ByteArray, inicio: Int, fim: Int, prefixo: ByteArray): Boolean {
            if (fim - inicio < prefixo.size) return false
            for (i in prefixo.indices) if (a[inicio + i] != prefixo[i]) return false
            return true
        }
    }
}

private fun ByteBuffer.texto(tamanho: Int) = ByteArray(tamanho).also { get(it) }

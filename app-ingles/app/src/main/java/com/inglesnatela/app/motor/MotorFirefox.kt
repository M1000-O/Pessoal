package com.inglesnatela.app.motor

import com.inglesnatela.app.nucleo.Lingua
import com.inglesnatela.app.nucleo.traducao.Alinhada
import com.inglesnatela.app.nucleo.traducao.Motor
import java.io.Closeable
import java.nio.ByteBuffer

/** Funções escritas em C++ (nativo/ponte.cpp). */
internal object PonteNativa {
    external fun criar(fios: Int): Long
    external fun carregar(motor: Long, sentido: Int, modelo: ByteBuffer, vocabulario: ByteBuffer)
    external fun traduzir(motor: Long, sentido: Int, textos: Array<ByteArray>): Array<ByteArray>
    external fun alinhar(motor: Long, sentido: Int, texto: ByteArray): Array<Any>?
    external fun liberar(motor: Long)
}

/**
 * O tradutor do Firefox rodando dentro do app, sem internet.
 *
 * Cada sentido ocupa bastante memória e só é carregado na primeira vez que é usado.
 * [abrir] entrega o conteúdo de um arquivo de modelo pelo nome.
 */
class MotorFirefox(private val fios: Int, private val abrir: (nome: String) -> ByteBuffer) : Motor, Closeable {
    private var motor = 0L
    private val carregado = BooleanArray(2)

    @Synchronized
    override fun traduzir(textos: List<String>, de: Lingua): List<String> {
        require(de != Lingua.OUTRA) { "só traduz de inglês ou português" }
        if (textos.isEmpty()) return emptyList()
        preparar(de)
        val entrada = Array(textos.size) { textos[it].toByteArray() }
        return PonteNativa.traduzir(motor, sentido(de), entrada).map { String(it) }
    }

    @Synchronized
    override fun alinhar(frase: String, de: Lingua): Alinhada? {
        require(de != Lingua.OUTRA) { "só traduz de inglês ou português" }
        if (frase.isBlank()) return null
        preparar(de)
        // O motor traduz uma linha por vez; trocar a quebra por espaço não muda as posições.
        val linha = frase.replace('\n', ' ').replace('\r', ' ').toByteArray()
        val (traducao, original, traduzido, chances) = PonteNativa.alinhar(motor, sentido(de), linha) ?: return null
        val saida = traducao as ByteArray
        return Alinhada(frase, String(saida), emLetras(linha, original as IntArray), emLetras(saida, traduzido as IntArray), chances as FloatArray)
    }

    /** O motor conta em bytes; o app, em letras. */
    private fun emLetras(texto: ByteArray, bytes: IntArray): List<IntRange> {
        val letras = IntArray(texto.size + 1)
        for (i in texto.indices) {
            val b = texto[i].toInt() and 0xFF
            // Só o primeiro byte de cada letra conta; os de quatro bytes (emoji) valem duas posições em Kotlin.
            letras[i + 1] = letras[i] + if (b in 0x80..0xBF) 0 else if (b >= 0xF0) 2 else 1
        }
        return bytes.toList().chunked(2).map { (inicio, fim) -> letras[inicio] until letras[fim] }
    }

    /** Deixa um sentido pronto antes da primeira tradução. */
    @Synchronized
    fun preparar(de: Lingua) {
        val sentido = sentido(de)
        if (carregado[sentido]) return
        if (motor == 0L) motor = PonteNativa.criar(fios)
        val par = if (de == Lingua.EN) "en-pt" else "pt-en"
        PonteNativa.carregar(motor, sentido, abrir("$par.modelo.bin"), abrir("vocabulario.spm"))
        carregado[sentido] = true
    }

    /** Devolve a memória. Traduzir de novo carrega tudo outra vez. */
    @Synchronized
    override fun close() {
        if (motor != 0L) PonteNativa.liberar(motor)
        motor = 0L
        carregado.fill(false)
    }

    private fun sentido(de: Lingua) = if (de == Lingua.EN) 0 else 1
}

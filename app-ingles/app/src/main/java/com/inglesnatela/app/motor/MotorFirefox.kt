package com.inglesnatela.app.motor

import com.inglesnatela.app.nucleo.Lingua
import com.inglesnatela.app.nucleo.traducao.Motor
import java.io.Closeable
import java.nio.ByteBuffer

/** Funções escritas em C++ (nativo/ponte.cpp). */
internal object PonteNativa {
    external fun criar(fios: Int): Long
    external fun carregar(motor: Long, sentido: Int, modelo: ByteBuffer, lexico: ByteBuffer, vocabulario: ByteBuffer)
    external fun traduzir(motor: Long, sentido: Int, textos: Array<ByteArray>): Array<ByteArray>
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

    /** Deixa um sentido pronto antes da primeira tradução. */
    @Synchronized
    fun preparar(de: Lingua) {
        val sentido = sentido(de)
        if (carregado[sentido]) return
        if (motor == 0L) motor = PonteNativa.criar(fios)
        val par = if (de == Lingua.EN) "en-pt" else "pt-en"
        PonteNativa.carregar(motor, sentido, abrir("$par.modelo.bin"), abrir("$par.lexico.bin"), abrir("vocabulario.spm"))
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

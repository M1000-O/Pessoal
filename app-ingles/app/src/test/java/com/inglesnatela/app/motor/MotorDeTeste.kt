package com.inglesnatela.app.motor

import org.junit.Assume.assumeTrue
import java.io.File
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption

/** O tradutor de verdade, rodando no computador com a versão Linux da ponte. */
object MotorDeTeste {
    private val app = File(System.getProperty("pasta.do.app") ?: ".")
    private val ponte = File(app, "src/test/nativo/libingles.so")
    private val modelos = File(app, "src/main/assets/modelos")

    val motor: MotorFirefox by lazy {
        // O Java só carrega o mesmo arquivo uma vez, e os testes de tela rodam separados dos outros: cada um usa a sua cópia.
        val copia = File.createTempFile("libingles", ".so").apply { deleteOnExit() }
        ponte.copyTo(copia, overwrite = true)
        System.load(copia.absolutePath)
        novo()
    }

    /** Outro motor, além do que os testes dividem. */
    fun novo() = MotorFirefox(fios = 2, abrir = ::abrir)

    /** Pula o teste quando a ponte ou os modelos ainda não foram preparados nesta máquina. */
    fun exigir(): MotorFirefox {
        assumeTrue("Rode nativo/compilar.sh linux e nativo/baixar-modelos.sh", ponte.exists() && modelos.exists())
        return motor
    }

    private fun abrir(nome: String): ByteBuffer =
        FileChannel.open(File(modelos, nome).toPath(), StandardOpenOption.READ).use {
            it.map(FileChannel.MapMode.READ_ONLY, 0, it.size())
        }
}

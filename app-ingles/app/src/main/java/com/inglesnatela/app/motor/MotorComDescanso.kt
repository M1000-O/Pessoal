package com.inglesnatela.app.motor

import com.inglesnatela.app.nucleo.Lingua
import com.inglesnatela.app.nucleo.traducao.Motor
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

/** Devolve a memória do tradutor quando ele passa alguns minutos parado. No próximo uso ele abre sozinho. */
class MotorComDescanso(private val motor: MotorFirefox, private val minutos: Long = 5) : Motor by motor {
    private val relogio = Executors.newSingleThreadScheduledExecutor { Thread(it, "descanso-do-motor").apply { isDaemon = true } }
    private var descanso: ScheduledFuture<*>? = null

    override fun traduzir(textos: List<String>, de: Lingua) = motor.traduzir(textos, de).also { adiar() }
    override fun preparar(de: Lingua) = motor.preparar(de).also { adiar() }
    override fun alinhar(frase: String, de: Lingua) = motor.alinhar(frase, de).also { adiar() }

    @Synchronized
    private fun adiar() {
        descanso?.cancel(false)
        descanso = relogio.schedule(motor::close, minutos, TimeUnit.MINUTES)
    }
}

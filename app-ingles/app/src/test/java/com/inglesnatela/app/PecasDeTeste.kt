package com.inglesnatela.app

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.inglesnatela.app.motor.MotorDeTeste
import com.inglesnatela.app.nucleo.dicionario.DicionarioDeTeste
import com.inglesnatela.app.nucleo.idioma.DetectorDeIdioma
import com.inglesnatela.app.nucleo.idioma.FrequenciasDeTeste
import com.inglesnatela.app.nucleo.traducao.Camadas
import com.inglesnatela.app.nucleo.traducao.ListasDeTeste
import kotlinx.coroutines.Dispatchers

/** O app inteiro com o tradutor de verdade e o dicionário pequeno dos testes. */
object PecasDeTeste {
    private val cerebro by lazy { Cerebro(Camadas(ListasDeTeste::ler), MotorDeTeste.exigir(), DicionarioDeTeste.dicionario, DetectorDeIdioma(FrequenciasDeTeste.exigir())) }

    /** Verdade quando alguém já abriu o cérebro das últimas peças montadas. */
    var abriu = false
        private set

    fun montar(): Pecas {
        val app = ApplicationProvider.getApplicationContext<Application>() as Aplicativo
        abriu = false
        return Pecas(app, Dispatchers.Main.immediate) { cerebro.also { abriu = true } }.also { app.pecas = it }
    }
}

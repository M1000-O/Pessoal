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

    fun montar(): Pecas {
        val app = ApplicationProvider.getApplicationContext<Application>() as Aplicativo
        return Pecas(app, Dispatchers.Main.immediate) { cerebro }.also { app.pecas = it }
    }
}

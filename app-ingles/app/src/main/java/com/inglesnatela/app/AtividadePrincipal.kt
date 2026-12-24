package com.inglesnatela.app

import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.inglesnatela.app.nucleo.Lingua
import com.inglesnatela.app.telas.Aba
import com.inglesnatela.app.telas.AppInteiro
import com.inglesnatela.app.telas.LocalPedirMicrofone
import com.inglesnatela.app.telas.MicrofoneDaAtividade
import com.inglesnatela.app.telas.ModeloDoApp

class AtividadePrincipal : ComponentActivity() {
    class Guardado(app: Application) : AndroidViewModel(app) {
        val modelo = ModeloDoApp(app.pecas, viewModelScope)
    }

    private val guardado by viewModels<Guardado> { viewModelFactory { initializer { Guardado(application) } } }
    val modelo get() = guardado.modelo
    private val microfone = MicrofoneDaAtividade(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val barras = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(barras, barras)
        setContent { CompositionLocalProvider(LocalPedirMicrofone provides microfone) { AppInteiro(modelo) } }
        if (savedInstanceState == null) atender(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        atender(intent)
    }

    private fun atender(pedido: Intent) {
        // Quem volta ao app pela lista de recentes não está pedindo de novo.
        if (pedido.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        if (pedido.getBooleanExtra(AJUSTES, false)) modelo.aba = Aba.AJUSTES
        val palavra = pedido.getStringExtra(PALAVRA) ?: return
        modelo.abrirPalavra(palavra, Lingua.entries.firstOrNull { it.name == pedido.getStringExtra(LINGUA) } ?: Lingua.EN)
    }

    companion object {
        private const val PALAVRA = "palavra"
        private const val LINGUA = "lingua"
        private const val AJUSTES = "ajustes"

        /** Abre o app no dicionário, na página da palavra. */
        fun naPalavra(contexto: Context, palavra: String, lingua: Lingua): Intent =
            Intent(contexto, AtividadePrincipal::class.java).putExtra(PALAVRA, palavra).putExtra(LINGUA, lingua.name)

        /** Abre o app onde o botão flutuante é ligado. */
        fun nosAjustes(contexto: Context): Intent = Intent(contexto, AtividadePrincipal::class.java).putExtra(AJUSTES, true)
    }
}

package com.inglesnatela.app

import android.Manifest
import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.inglesnatela.app.telas.AppInteiro
import com.inglesnatela.app.telas.LocalPedirMicrofone
import com.inglesnatela.app.telas.ModeloDoApp
import com.inglesnatela.app.telas.PedirMicrofone

class AtividadePrincipal : ComponentActivity() {
    class Guardado(app: Application) : AndroidViewModel(app) {
        val modelo = ModeloDoApp(app.pecas, viewModelScope)
    }

    private val guardado by viewModels<Guardado>()
    private var depoisDaPermissao: (() -> Unit)? = null
    private val permissao = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        depoisDaPermissao?.invoke()
        depoisDaPermissao = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val barras = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(barras, barras)
        val microfone = PedirMicrofone { depois ->
            if (pecas.ouvinte.temPermissao) depois() else {
                depoisDaPermissao = depois
                permissao.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
        setContent { CompositionLocalProvider(LocalPedirMicrofone provides microfone) { AppInteiro(guardado.modelo) } }
    }
}

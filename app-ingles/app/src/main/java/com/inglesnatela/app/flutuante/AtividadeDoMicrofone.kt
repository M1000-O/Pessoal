package com.inglesnatela.app.flutuante

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.inglesnatela.app.telas.abrir

/** Só uma atividade pode pedir a permissão do microfone. Esta é invisível e some depois da resposta. */
class AtividadeDoMicrofone : ComponentActivity() {
    private val permissao = registerForActivityResult(ActivityResultContracts.RequestPermission()) { finish() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) permissao.launch(Manifest.permission.RECORD_AUDIO)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) depois.also { depois = null }?.invoke()
    }

    companion object {
        private var depois: (() -> Unit)? = null

        fun pedir(contexto: Context, depois: () -> Unit) {
            this.depois = depois
            if (!abrir(contexto, Intent(contexto, AtividadeDoMicrofone::class.java))) { this.depois = null; depois() }
        }
    }
}

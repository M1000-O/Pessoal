package com.inglesnatela.app

import android.app.Application

class Aplicativo : Application() {
    /** Os testes trocam por uma versão sem o tradutor de verdade. */
    var pecas: Pecas
        get() = atuais ?: Pecas(this).also { atuais = it }
        set(novas) { atuais = novas }
    private var atuais: Pecas? = null
}

package com.inglesnatela.app.nucleo

/** As línguas que o app distingue. OUTRA é todo texto que não deve ser traduzido. */
enum class Lingua {
    EN, PT, OUTRA;

    val oposta: Lingua
        get() = when (this) {
            EN -> PT
            PT -> EN
            OUTRA -> OUTRA
        }
}

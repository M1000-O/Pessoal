package com.inglesnatela.app.voz

import android.content.Context
import android.media.AudioAttributes
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.inglesnatela.app.nucleo.Lingua
import com.inglesnatela.app.nucleo.pronuncia.Sotaque
import com.inglesnatela.app.nucleo.texto.separarFrases
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale

/** FALTA_VOZ: o aparelho lê textos, mas não tem voz em inglês. SEM_MOTOR: não lê nada. */
enum class EstadoDaVoz { CARREGANDO, PRONTA, FALTA_VOZ, SEM_MOTOR }

/** O que está sendo lido e em que pedaço do texto a voz está. */
data class Lendo(val texto: String, val devagar: Boolean, val trecho: IntRange?, internal val numero: Int)

/** Lê textos em voz alta com a voz do próprio Android. */
class Leitor(private val contexto: Context) {
    private val _estado = MutableStateFlow(EstadoDaVoz.CARREGANDO)
    val estado: StateFlow<EstadoDaVoz> = _estado.asStateFlow()

    private val _lendo = MutableStateFlow<Lendo?>(null)
    val lendo: StateFlow<Lendo?> = _lendo.asStateFlow()

    var sotaque = Sotaque.AMERICANO
    /** 1 é a velocidade normal. */
    var velocidade = 1f

    private var numero = 0
    private var pedido: (() -> Unit)? = null
    private var voz = criar()

    private fun criar() = TextToSpeech(contexto) { resultado -> iniciado(resultado) }

    private fun iniciado(resultado: Int) {
        if (resultado != TextToSpeech.SUCCESS) {
            _estado.value = EstadoDaVoz.SEM_MOTOR
            return
        }
        voz.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
        voz.setOnUtteranceProgressListener(avisos)
        _estado.value = if (vozPara(Lingua.EN) != null) EstadoDaVoz.PRONTA else EstadoDaVoz.FALTA_VOZ
        pedido?.invoke()
        pedido = null
    }

    /** Tenta de novo depois que a pessoa instalou uma voz. */
    fun verificar() {
        if (_estado.value == EstadoDaVoz.PRONTA || _estado.value == EstadoDaVoz.CARREGANDO) return
        voz.shutdown()
        _estado.value = EstadoDaVoz.CARREGANDO
        voz = criar()
    }

    fun falar(texto: String, lingua: Lingua, devagar: Boolean = false) {
        if (texto.isBlank()) return
        if (_estado.value == EstadoDaVoz.CARREGANDO) {
            pedido = { falar(texto, lingua, devagar) }
            return
        }
        val escolhida = vozPara(lingua) ?: return
        voz.voice = escolhida
        voz.setSpeechRate(if (devagar) velocidade * DEVAGAR else velocidade)
        val partes = partes(texto)
        val este = ++numero
        _lendo.value = Lendo(texto, devagar, null, este)
        for ((i, parte) in partes.withIndex()) {
            val (inicio, trecho) = parte
            voz.speak(trecho, if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, "$este:$inicio")
        }
        ultimaParte = "$este:${partes.last().first}"
    }

    fun parar() {
        pedido = null
        _lendo.value = null
        voz.stop()
    }

    fun fechar() {
        parar()
        voz.shutdown()
    }

    @Volatile private var ultimaParte = ""

    private val avisos = object : UtteranceProgressListener() {
        override fun onStart(id: String) = Unit
        override fun onRangeStart(id: String, inicio: Int, fim: Int, quadro: Int) {
            val (de, onde) = id.split(':').map(String::toInt)
            _lendo.update { if (it?.numero == de && fim > inicio) it.copy(trecho = onde + inicio until onde + fim) else it }
        }
        override fun onDone(id: String) = acabou(id)
        override fun onStop(id: String, interrompida: Boolean) = acabou(id)
        @Deprecated("Exigido pelo Android") override fun onError(id: String) = acabou(id)
        override fun onError(id: String, erro: Int) = acabou(id)

        private fun acabou(id: String) {
            if (id == ultimaParte) _lendo.update { if (it?.numero == id.substringBefore(':').toInt()) null else it }
        }
    }

    /** Uma frase por vez, para a pausa ficar natural, e nenhuma maior do que o Android aceita. */
    private fun partes(texto: String): List<Pair<Int, String>> {
        val maximo = TextToSpeech.getMaxSpeechInputLength()
        return separarFrases(texto).flatMap { frase ->
            val pedacos = ArrayList<Pair<Int, String>>()
            var i = 0
            while (frase.texto.length - i > maximo) {
                val corte = frase.texto.lastIndexOf(' ', i + maximo).takeIf { it > i } ?: (i + maximo)
                pedacos += frase.inicio + i to frase.texto.substring(i, corte)
                i = corte
            }
            pedacos += frase.inicio + i to frase.texto.substring(i)
            pedacos
        }
    }

    /** A melhor voz já instalada para a língua: primeiro o sotaque, depois as que não usam internet, depois a qualidade. */
    private fun vozPara(lingua: Lingua): Voice? {
        val pedido = localDe(lingua, sotaque)
        // Alguns aparelhos falham ao listar as vozes; aí vale a pergunta simples sobre a língua.
        val vozes = runCatching { voz.voices }.getOrNull().orEmpty()
        return vozes.filter { it.locale.language == pedido.language && TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty() }
            .sortedWith(compareByDescending<Voice> { it.locale.country == pedido.country }.thenBy { it.isNetworkConnectionRequired }.thenByDescending { it.quality }.thenBy { it.name })
            .firstOrNull()
    }

    private companion object {
        const val DEVAGAR = 0.55f
    }
}

fun localDe(lingua: Lingua, sotaque: Sotaque): Locale = when {
    lingua == Lingua.PT -> Locale.forLanguageTag("pt-BR")
    sotaque == Sotaque.BRITANICO -> Locale.UK
    else -> Locale.US
}

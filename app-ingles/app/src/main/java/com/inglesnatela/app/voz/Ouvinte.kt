package com.inglesnatela.app.voz

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.inglesnatela.app.nucleo.Lingua
import com.inglesnatela.app.nucleo.pronuncia.Sotaque
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn

enum class ErroDeFala(val aviso: String) {
    SEM_PERMISSAO("Para ouvir você falar, o app precisa da permissão do microfone."),
    SEM_RECONHECEDOR("Este aparelho não tem reconhecimento de fala. Instale ou atualize o app Google na Play Store."),
    FALTA_LINGUA("O reconhecimento de fala deste aparelho ainda não tem inglês. Baixe o idioma nas configurações de voz do Google."),
    SEM_INTERNET("O reconhecimento de fala do Android precisou de internet e não conseguiu. Confira a conexão e tente de novo."),
    NADA_OUVIDO("Não ouvi nada. Toque no microfone e fale mais perto do celular."),
    OCUPADO("O microfone está em uso. Espere um instante e tente de novo."),
    OUTRO("O reconhecimento de fala falhou. Tente de novo."),
}

sealed interface EventoDeFala {
    /** Já pode falar. */
    data object Pronto : EventoDeFala
    data class Parcial(val texto: String) : EventoDeFala
    /** Tudo o que o aparelho acha que ouviu, o mais provável primeiro. */
    data class Ouvido(val hipoteses: List<String>) : EventoDeFala
    data class Erro(val motivo: ErroDeFala) : EventoDeFala
}

/** Ouve uma frase pelo microfone com o reconhecimento de fala do próprio Android. */
class Ouvinte(private val contexto: Context) {
    val disponivel: Boolean get() = SpeechRecognizer.isRecognitionAvailable(contexto)
    val temPermissao: Boolean get() = contexto.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    /** Ouve até a pessoa parar de falar. Cancelar a coleta solta o microfone. */
    fun ouvir(lingua: Lingua, sotaque: Sotaque): Flow<EventoDeFala> = callbackFlow {
        fun falhar(motivo: ErroDeFala) {
            trySend(EventoDeFala.Erro(motivo))
            close()
        }
        if (!disponivel) return@callbackFlow falhar(ErroDeFala.SEM_RECONHECEDOR)
        if (!temPermissao) return@callbackFlow falhar(ErroDeFala.SEM_PERMISSAO)

        val reconhecedor = SpeechRecognizer.createSpeechRecognizer(contexto)
        reconhecedor.setRecognitionListener(escuta(this, ::falhar))
        reconhecedor.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, localDe(lingua, sotaque).toLanguageTag())
                .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, contexto.packageName)
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5),
        )
        awaitClose { reconhecedor.destroy() }
    }.flowOn(Dispatchers.Main.immediate)

    private fun escuta(saida: ProducerScope<EventoDeFala>, falhar: (ErroDeFala) -> Unit) = object : RecognitionListener {
        private fun textos(b: Bundle?) = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty().filter { it.isNotBlank() }

        override fun onReadyForSpeech(b: Bundle?) { saida.trySend(EventoDeFala.Pronto) }
        override fun onPartialResults(b: Bundle?) { textos(b).firstOrNull()?.let { saida.trySend(EventoDeFala.Parcial(it)) } }
        override fun onResults(b: Bundle?) {
            val hipoteses = textos(b)
            if (hipoteses.isEmpty()) return falhar(ErroDeFala.NADA_OUVIDO)
            saida.trySend(EventoDeFala.Ouvido(hipoteses))
            saida.close()
        }
        override fun onError(codigo: Int) = falhar(motivo(codigo))
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(volume: Float) = Unit
        override fun onBufferReceived(b: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit
        override fun onEvent(tipo: Int, b: Bundle?) = Unit
    }

    private fun motivo(codigo: Int) = when (codigo) {
        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> ErroDeFala.NADA_OUVIDO
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER -> ErroDeFala.SEM_INTERNET
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> ErroDeFala.SEM_PERMISSAO
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> ErroDeFala.OCUPADO
        else -> if (Build.VERSION.SDK_INT >= 31 && (codigo == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED || codigo == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE)) ErroDeFala.FALTA_LINGUA else ErroDeFala.OUTRO
    }
}

package com.inglesnatela.app.voz

import android.Manifest
import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.Looper
import android.speech.RecognitionService
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.test.core.app.ApplicationProvider
import com.inglesnatela.app.nucleo.Lingua
import com.inglesnatela.app.nucleo.pronuncia.Sotaque
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowSpeechRecognizer

@RunWith(RobolectricTestRunner::class)
class OuvinteTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val ouvinte = Ouvinte(app)
    private val eventos = ArrayList<EventoDeFala>()
    private val reconhecedor get() = shadowOf(ShadowSpeechRecognizer.getLatestSpeechRecognizer())

    private fun comReconhecedor(permissao: Boolean = true) {
        val servico = ComponentName("com.exemplo.voz", "Servico")
        shadowOf(app.packageManager).addServiceIfNotPresent(servico)
        shadowOf(app.packageManager).addIntentFilterForService(servico, IntentFilter(RecognitionService.SERVICE_INTERFACE))
        if (permissao) shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO)
    }

    private fun ouvir(lingua: Lingua = Lingua.EN): Job = CoroutineScope(Dispatchers.Main.immediate).launch { ouvinte.ouvir(lingua, Sotaque.AMERICANO).collect { eventos += it } }.also { esperar() }

    private fun esperar() = shadowOf(Looper.getMainLooper()).idle()
    private fun textos(vararg t: String) = Bundle().apply { putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, arrayListOf(*t)) }

    @Test fun `ouve em ingles e entrega todas as hipoteses`() {
        comReconhecedor()
        val escuta = ouvir()
        assertEquals("en-US", reconhecedor.lastRecognizerIntent.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE))
        reconhecedor.triggerOnReadyForSpeech(Bundle())
        reconhecedor.triggerOnPartialResults(textos("I am"))
        reconhecedor.triggerOnResults(textos("I am going", "I'm going"))
        esperar()
        assertEquals(listOf(EventoDeFala.Pronto, EventoDeFala.Parcial("I am"), EventoDeFala.Ouvido(listOf("I am going", "I'm going"))), eventos)
        assertTrue("termina sozinho", escuta.isCompleted)
        assertTrue(reconhecedor.isDestroyed)
    }

    @Test fun `sem permissao ou sem reconhecedor explica o motivo`() {
        assertFalse(ouvinte.disponivel)
        ouvir()
        assertEquals(EventoDeFala.Erro(ErroDeFala.SEM_RECONHECEDOR), eventos.single())
        eventos.clear()
        comReconhecedor(permissao = false)
        assertTrue(ouvinte.disponivel)
        ouvir()
        assertEquals(EventoDeFala.Erro(ErroDeFala.SEM_PERMISSAO), eventos.single())
    }

    @Test fun `erros do aparelho viram avisos claros`() {
        comReconhecedor()
        val casos = mapOf(
            SpeechRecognizer.ERROR_NO_MATCH to ErroDeFala.NADA_OUVIDO,
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT to ErroDeFala.NADA_OUVIDO,
            SpeechRecognizer.ERROR_NETWORK to ErroDeFala.SEM_INTERNET,
            SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE to ErroDeFala.FALTA_LINGUA,
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS to ErroDeFala.SEM_PERMISSAO,
            SpeechRecognizer.ERROR_AUDIO to ErroDeFala.OUTRO,
        )
        for ((codigo, erro) in casos) {
            eventos.clear()
            ouvir()
            reconhecedor.triggerOnError(codigo)
            esperar()
            assertEquals(EventoDeFala.Erro(erro), eventos.single())
        }
        assertTrue(ErroDeFala.entries.all { it.aviso.isNotBlank() })
    }

    @Test fun `desistir solta o microfone`() {
        comReconhecedor()
        val escuta = ouvir(Lingua.PT)
        assertEquals("pt-BR", reconhecedor.lastRecognizerIntent.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE))
        val este = reconhecedor
        escuta.cancel()
        esperar()
        assertTrue(este.isDestroyed)
    }
}

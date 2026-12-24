package com.inglesnatela.app.voz

import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import androidx.test.core.app.ApplicationProvider
import com.inglesnatela.app.nucleo.Lingua
import com.inglesnatela.app.nucleo.pronuncia.Sotaque
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowTextToSpeech
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
class LeitorTest {
    private val leitor = Leitor(ApplicationProvider.getApplicationContext())
    private val fala get() = shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance())

    @After fun limpar() = ShadowTextToSpeech.reset()

    private fun iniciar(resultado: Int = TextToSpeech.SUCCESS) {
        fala.onInitListener.onInit(resultado)
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun voz(nome: String, idioma: Locale, qualidade: Int = Voice.QUALITY_NORMAL, rede: Boolean = false, falta: Boolean = false) =
        ShadowTextToSpeech.addVoice(Voice(nome, idioma, qualidade, Voice.LATENCY_NORMAL, rede, if (falta) setOf(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) else emptySet()))

    @Test fun `le em ingles com o sotaque escolhido`() {
        voz("us", Locale.US); voz("gb", Locale.UK); voz("br", Locale.forLanguageTag("pt-BR"))
        iniciar()
        assertEquals(EstadoDaVoz.PRONTA, leitor.estado.value)
        leitor.falar("Good morning", Lingua.EN)
        assertEquals("Good morning" to "us", fala.lastSpokenText to fala.currentVoice.name)
        leitor.sotaque = Sotaque.BRITANICO
        leitor.falar("Good evening", Lingua.EN)
        assertEquals("gb", fala.currentVoice.name)
        leitor.falar("Bom dia", Lingua.PT)
        assertEquals("br", fala.currentVoice.name)
    }

    @Test fun `prefere a voz melhor que funciona sem internet`() {
        voz("rede", Locale.US, Voice.QUALITY_VERY_HIGH, rede = true)
        voz("simples", Locale.US, Voice.QUALITY_LOW)
        voz("boa", Locale.US, Voice.QUALITY_HIGH)
        voz("nao-baixada", Locale.US, Voice.QUALITY_VERY_HIGH, falta = true)
        iniciar()
        leitor.falar("Hello", Lingua.EN)
        assertEquals("boa", fala.currentVoice.name)
    }

    @Test fun `sem voz em ingles avisa que falta`() {
        voz("br", Locale.forLanguageTag("pt-BR"))
        iniciar()
        assertEquals(EstadoDaVoz.FALTA_VOZ, leitor.estado.value)
        leitor.falar("Hello", Lingua.EN)
        assertNull("não lê inglês com voz brasileira", fala.lastSpokenText)
    }

    @Test fun `sem o sotaque pedido usa outro ingles`() {
        voz("gb", Locale.UK)
        iniciar()
        assertEquals(EstadoDaVoz.PRONTA, leitor.estado.value)
        leitor.falar("Hello", Lingua.EN)
        assertEquals("gb", fala.currentVoice.name)
    }

    @Test fun `aparelho sem leitor de texto`() {
        iniciar(TextToSpeech.ERROR)
        assertEquals(EstadoDaVoz.SEM_MOTOR, leitor.estado.value)
        leitor.falar("Hello", Lingua.EN)
        assertNull(leitor.lendo.value)
    }

    @Test fun `o que foi pedido antes de o leitor ficar pronto e lido depois`() {
        voz("us", Locale.US)
        assertEquals(EstadoDaVoz.CARREGANDO, leitor.estado.value)
        leitor.falar("Hello there", Lingua.EN)
        iniciar()
        assertEquals("Hello there", fala.lastSpokenText)
    }

    @Test fun `mostra a palavra que esta sendo lida`() {
        voz("us", Locale.US)
        iniciar()
        leitor.falar("Good morning. How are you?", Lingua.EN)
        assertEquals("Good morning. How are you?", leitor.lendo.value?.texto)
        val avisos = fala.utteranceProgressListener
        // A segunda frase é lida em separado, mas a posição vale para o texto inteiro.
        assertEquals(listOf("Good morning.", "How are you?"), fala.spokenTextList)
        avisos.onRangeStart("${leitor.lendo.value!!.numero}:14", 0, 3, 0)
        assertEquals(14..16, leitor.lendo.value?.trecho)
        avisos.onDone("${leitor.lendo.value!!.numero}:14")
        shadowOf(Looper.getMainLooper()).idle()
        assertNull(leitor.lendo.value)
    }

    @Test fun `parar cala a leitura`() {
        voz("us", Locale.US)
        iniciar()
        leitor.falar("Hello", Lingua.EN)
        leitor.parar()
        assertTrue(fala.isStopped)
        assertNull(leitor.lendo.value)
    }

    @Test fun `texto comprido e lido em partes`() {
        voz("us", Locale.US)
        iniciar()
        val texto = List(900) { "word$it" }.joinToString(" ")
        leitor.falar(texto, Lingua.EN)
        assertTrue(fala.spokenTextList.all { it.length <= TextToSpeech.getMaxSpeechInputLength() })
        assertEquals(texto.replace(" ", ""), fala.spokenTextList.joinToString("").replace(" ", ""))
    }
}

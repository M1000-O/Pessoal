package com.inglesnatela.app.flutuante

import android.app.Activity
import android.app.Application
import android.app.PendingIntent
import android.content.ClipboardManager
import android.content.Intent
import android.service.quicksettings.TileService
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.height
import androidx.test.core.app.ApplicationProvider
import com.inglesnatela.app.AtividadePrincipal
import com.inglesnatela.app.Pecas
import com.inglesnatela.app.PecasDeTeste
import com.inglesnatela.app.telas.Aba
import com.inglesnatela.app.telas.esperar
import com.inglesnatela.app.telas.tocarNaPalavra
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers
import java.lang.reflect.Proxy

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class PainelEscreverTest {
    @get:Rule val tela = createEmptyComposeRule()
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private lateinit var pecas: Pecas
    private var painel: ActivityController<PainelEscrever>? = null

    @Before fun montar() { pecas = PecasDeTeste.montar() }
    @After fun fechar() { painel?.pause()?.stop()?.destroy() }

    private fun abrir(pedido: Intent): PainelEscrever = Robolectric.buildActivity(PainelEscrever::class.java, pedido).setup().also { painel = it }.get()
    private fun escrever() = abrir(PainelEscrever.pedido(app))
    private fun selecionado(texto: String, podeTrocar: Boolean = false) =
        abrir(Intent(Intent.ACTION_PROCESS_TEXT).setType("text/plain").putExtra(Intent.EXTRA_PROCESS_TEXT, texto).putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, !podeTrocar))

    private fun existe(texto: String) = tela.onAllNodes(hasText(texto)).fetchSemanticsNodes().isNotEmpty()
    private val copiado get() = app.getSystemService(ClipboardManager::class.java).primaryClip?.getItemAt(0)?.text?.toString()

    @Test fun `portugues entra e ingles sai sem escolher direcao, e copiar volta para o app de antes`() {
        val atividade = escrever()
        tela.onNodeWithText("Escreva em português").assertExists()
        tela.onNode(hasSetTextAction()).performTextInput("O motorista chegou tarde.")
        tela.esperar("The driver arrived late.")
        assertFalse("o português já está na caixa", existe("português"))
        tela.onNodeWithContentDescription("Copiar o inglês").performClick()
        tela.waitUntil(5_000) { atividade.isFinishing }
        assertEquals("The driver arrived late.", copiado)
    }

    @Test fun `o painel e pequeno e so cresce quando a pessoa pede mais`() {
        fun altura() = tela.onNodeWithTag("painel").getUnclippedBoundsInRoot().height.value
        escrever()
        assertTrue("vazio: ${altura()}", altura() <= 56f)
        tela.onNode(hasSetTextAction()).performTextInput("O motorista chegou tarde.")
        tela.esperar("The driver arrived late.")
        tela.waitForIdle()
        assertTrue("com a frase: ${altura()}", altura() <= 150f)
        tela.onNodeWithText("mais").performClick()
        tela.waitForIdle()
        assertTrue("inteiro: ${altura()}", altura() in 151f..891f * 0.6f)
    }

    @Test fun `o texto que veio de outro app mostra a traducao inteira mesmo quando e comprido`() {
        selecionado("Make sure the trailer is sealed before you leave the yard. If the seal is broken, call support right away.")
        tela.esperar("Certifique-se de que", parte = true)
        val altura = tela.onNodeWithTag("painel").getUnclippedBoundsInRoot().height.value
        assertTrue("altura $altura", altura <= 260f)
    }

    @Test fun `copiar logo depois de escrever leva o que esta escrito agora`() {
        val atividade = escrever()
        val caixa = tela.onNode(hasSetTextAction())
        caixa.performTextInput("O motorista chegou tarde.")
        tela.esperar("The driver arrived late.")
        tela.mainClock.autoAdvance = false
        caixa.performTextReplacement("O caminhão está na estrada.")
        tela.onNodeWithContentDescription("Copiar o inglês").performClick()
        tela.mainClock.autoAdvance = true
        tela.waitUntil(15_000) { atividade.isFinishing }
        assertEquals("The truck is on the road.", copiado)
    }

    @Test fun `quem escreve em ingles recebe em portugues`() {
        escrever()
        tela.onNode(hasSetTextAction()).performTextInput("The load is ready for pickup.")
        tela.esperar("A carga está pronta para a retirada.")
        tela.onNodeWithContentDescription("Copiar o português").performClick()
        tela.waitUntil(5_000) { copiado == "A carga está pronta para a retirada." }
    }

    @Test fun `texto selecionado em outro app ja chega traduzido`() {
        selecionado("  The load is ready for pickup.\n")
        tela.esperar("A carga está pronta para a retirada.")
        assertTrue("sem caixa de escrever nem teclado", tela.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isEmpty())
        tela.onNodeWithText("The load is ready for pickup.").performScrollTo().tocarNaPalavra("load")
        tela.esperar("carga")
        tela.onNodeWithContentDescription("Voltar para a frase").performClick()
        tela.esperar("A carga está pronta para a retirada.")
    }

    @Test fun `uma palavra selecionada abre direto o cartao dela`() {
        selecionado("driver")
        tela.esperar("motorista", parte = true)
        tela.onNodeWithText("driver").assertExists()
    }

    @Test fun `texto que esta sendo escrito em outro app pode ser trocado pelo ingles`() {
        val atividade = selecionado("O motorista chegou tarde.", podeTrocar = true)
        tela.esperar("The driver arrived late.")
        tela.onNodeWithContentDescription("Trocar pelo inglês").performClick()
        tela.waitUntil(5_000) { atividade.isFinishing }
        assertEquals(Activity.RESULT_OK, shadowOf(atividade).resultCode)
        assertEquals("The driver arrived late.", shadowOf(atividade).resultIntent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT))
    }

    @Test fun `texto compartilhado ja chega traduzido`() {
        abrir(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "The driver arrived late."))
        tela.esperar("O motorista chegou tarde.")
        assertFalse(existe("Trocar"))
    }

    @Test fun `o botao flutuante sai da frente do painel e tocar fora fecha`() {
        val atividade = escrever()
        assertTrue(pecas.semBotao.value)
        tela.onNodeWithContentDescription("Fechar").performClick()
        assertTrue(atividade.isFinishing)
        painel!!.pause()
        assertFalse(pecas.semBotao.value)
    }

    @Test fun `com o servico desligado o atalho do painel rapido mostra onde se liga`() {
        val atalho = Robolectric.setupService(AtalhoNoPainelRapido::class.java)
        // Quem abre a tela é o painel do Android, que não existe aqui.
        var aberto: PendingIntent? = null
        val painelDoAndroid = Class.forName("android.service.quicksettings.IQSService")
        ReflectionHelpers.setField(TileService::class.java, atalho, "mService", Proxy.newProxyInstance(painelDoAndroid.classLoader, arrayOf(painelDoAndroid)) { _, _, dados ->
            aberto = dados?.filterIsInstance<PendingIntent>()?.firstOrNull() ?: aberto
            null
        })
        atalho.onClick()
        val pedido = shadowOf(aberto).savedIntent
        assertEquals(AtividadePrincipal::class.java.name, pedido.component?.className)
        val atividade = Robolectric.buildActivity(AtividadePrincipal::class.java, pedido).setup()
        assertEquals(Aba.AJUSTES, atividade.get().modelo.aba)
        atividade.pause().stop().destroy()
    }
}

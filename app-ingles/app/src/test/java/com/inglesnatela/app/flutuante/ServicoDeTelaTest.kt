package com.inglesnatela.app.flutuante

import android.accessibilityservice.AccessibilityService
import android.app.Application
import android.app.Notification
import android.content.Context
import android.content.Intent
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.inglesnatela.app.AtividadePrincipal
import com.inglesnatela.app.Pecas
import com.inglesnatela.app.PecasDeTeste
import com.inglesnatela.app.flutuante.TelaDoAndroidTest.Companion.janelaDoAndroid
import com.inglesnatela.app.flutuante.TelaDoAndroidTest.Companion.noDoAndroid
import com.inglesnatela.app.nucleo.Lingua
import com.inglesnatela.app.telas.Aba
import com.inglesnatela.app.telas.esperar
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowToast
import org.robolectric.shadows.ShadowWindowManagerImpl
import java.time.Duration

/** O serviço inteiro, com o tradutor de verdade. Sem foto: a leitura da imagem só roda em um celular. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class ServicoDeTelaTest {
    @get:Rule val tela = createEmptyComposeRule()
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private lateinit var pecas: Pecas
    private lateinit var servico: ServicoDeTela
    private val ligado get() = servico.ligado!!

    @Before fun ligar() {
        pecas = PecasDeTeste.montar()
        servico = Robolectric.setupService(ServicoDeTela::class.java)
        val inteira = Area(0, 0, 1080, 2340)
        val fretes = noDoAndroid(inteira, filhos = listOf(
            noDoAndroid(Area(40, 300, 1040, 360), "The driver arrived late."),
            noDoAndroid(Area(40, 500, 1040, 560), "The load is ready for pickup."),
        ))
        shadowOf(servico).setWindows(listOf(janelaDoAndroid(AccessibilityWindowInfo.TYPE_APPLICATION, inteira, fretes)))
        shadowOf(servico).setTakeScreenshotErrorCode(AccessibilityService.ERROR_TAKE_SCREENSHOT_INTERNAL_ERROR)
        servico.onServiceConnected()
        esperar()
    }

    @After fun desligar() { servico.onDestroy() }

    private fun esperar(ms: Long = 50) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
    private val janelas get() = Shadow.extract<ShadowWindowManagerImpl>(servico.getSystemService(Context.WINDOW_SERVICE) as WindowManager).views
    private val botao: View? get() = janelas.firstOrNull { it.contentDescription == "Traduzir a tela" && it.visibility == View.VISIBLE }
    private val camada: View? get() = janelas.firstOrNull { it.contentDescription != "Traduzir a tela" && it.visibility == View.VISIBLE }
    private fun existe(texto: String) = tela.onAllNodes(hasText(texto) or hasContentDescription(texto)).fetchSemanticsNodes().isNotEmpty()

    private fun traduzir() {
        botao!!.performClick()
        tela.esperar("O motorista chegou tarde.")
    }

    private fun aconteceu(tipo: Int, pacote: String, classe: String = "android.app.Activity", mais: AccessibilityEvent.() -> Unit = {}) {
        servico.onAccessibilityEvent(AccessibilityEvent(tipo).apply { packageName = pacote; className = classe; mais() })
        esperar()
    }

    private fun avisar(acao: String) { app.sendBroadcast(Intent(acao)); esperar() }

    @Test fun `um toque traduz a tela de outro app e fechar traz o botao de volta`() {
        assertEquals("o botão não cobre as barras nem sai da tela", 1f, Area(0, 0, 1080, 2340).cobre((botao!!.layoutParams as WindowManager.LayoutParams).run { Area(x, y, x + width, y + height) }))
        assertEquals(null, camada)
        traduzir()
        assertTrue(existe("A carga está pronta para a retirada."))
        assertEquals("o botão não fica por cima da tradução", null, botao)
        tela.onNodeWithContentDescription("Fechar a tradução").performClick()
        esperar()
        assertEquals(null, camada)
        assertNotNull(botao)
    }

    @Test fun `as listas e o dicionario abrem com o botao, para o primeiro toque nao esperar`() {
        assertTrue(PecasDeTeste.abriu)
    }

    @Test fun `a traducao nao cresce para baixo dos botoes`() {
        val inteira = Area(0, 0, 1080, 2340)
        val b = (botao!!.layoutParams as WindowManager.LayoutParams)
        // Um texto que termina antes do botão, dentro de um cartão que vai até a borda da tela.
        val titulo = noDoAndroid(Area(b.x - 400, b.y + 20, b.x - 60, b.y + 80), "Drive safely this winter.")
        val cartao = noDoAndroid(Area(40, b.y, 1080, b.y + 100), filhos = listOf(titulo)) { isClickable = true }
        shadowOf(servico).setWindows(listOf(janelaDoAndroid(AccessibilityWindowInfo.TYPE_APPLICATION, inteira, noDoAndroid(inteira, filhos = listOf(cartao)))))
        botao!!.performClick()
        tela.esperar("Dirija com segurança neste inverno.")
        val traducao = tela.onNodeWithText("Dirija com segurança neste inverno.").fetchSemanticsNode().boundsInRoot
        val fechar = tela.onNodeWithContentDescription("Fechar a tradução").fetchSemanticsNode().boundsInRoot
        assertTrue("$traducao embaixo de $fechar", traducao.right <= fechar.left)
    }

    @Test fun `o botao some quando so atrapalha`() {
        pecas.semBotao.value = true
        esperar()
        assertEquals("dentro do próprio app", null, botao)
        pecas.semBotao.value = false
        esperar()
        assertNotNull(botao)
        shadowOf(app.getSystemService(android.app.KeyguardManager::class.java)).setKeyguardLocked(true)
        avisar(Intent.ACTION_SCREEN_OFF)
        assertEquals("com o celular bloqueado", null, botao)
        avisar(Intent.ACTION_SCREEN_ON)
        assertEquals("ainda bloqueado", null, botao)
        avisar(Intent.ACTION_USER_PRESENT)
        assertNotNull(botao)
        pecas.preferencias.mudar { it.copy(botaoVisivel = false) }
        esperar()
        assertEquals("a pessoa pediu", null, botao)
    }

    @Test fun `a traducao sai da frente quando outra coisa pede a tela`() {
        traduzir()
        for ((pacote, classe) in listOf("com.fretes" to "com.fretes.Aviso", app.packageName to "x", "com.android.systemui" to "com.android.systemui.volume.VolumeDialogImpl\$CustomDialog")) aconteceu(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED, pacote, classe)
        assertNotNull("o próprio app lido, o nosso e o volume não atrapalham", camada)
        aconteceu(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED, "com.whatsapp")
        assertEquals("abriu outro app", null, camada)
        assertNotNull(botao)

        traduzir()
        avisar(Intent.ACTION_CLOSE_SYSTEM_DIALOGS)
        assertEquals("foi para a tela inicial", null, camada)

        traduzir()
        avisar(Intent.ACTION_SCREEN_OFF)
        assertEquals("apagou a tela", null, camada)
        avisar(Intent.ACTION_SCREEN_ON)

        traduzir()
        fun chegou(tipo: String) = aconteceu(AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED, "com.android.phone") { parcelableData = Notification.Builder(app, "x").setCategory(tipo).build() }
        chegou(Notification.CATEGORY_MESSAGE)
        assertNotNull("mensagem espera", camada)
        chegou(Notification.CATEGORY_CALL)
        assertEquals("ligação não espera", null, camada)
    }

    @Test fun `sem foto a traducao sai quando a tela de baixo rola`() {
        traduzir()
        aconteceu(AccessibilityEvent.TYPE_VIEW_SCROLLED, app.packageName)
        assertNotNull("rolou o nosso cartão", camada)
        aconteceu(AccessibilityEvent.TYPE_VIEW_SCROLLED, "com.fretes")
        assertEquals(null, camada)
    }

    @Test fun `so escuta os outros apps enquanto a traducao esta na tela`() {
        assertEquals(0, ligado.escutando)
        traduzir()
        assertTrue(ligado.escutando and AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED != 0)
        tela.onNodeWithContentDescription("Fechar a tradução").performClick()
        esperar()
        assertEquals(0, ligado.escutando)
    }

    @Test fun `voltar fecha uma coisa de cada vez`() {
        fun voltar() { for (acao in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) camada!!.dispatchKeyEvent(KeyEvent(acao, KeyEvent.KEYCODE_BACK)); esperar() }
        traduzir()
        tela.onNodeWithText("O motorista chegou tarde.").performClick()
        tela.esperar("The driver arrived late.")
        voltar()
        assertFalse("fecha o cartão", existe("Fechar o cartão"))
        assertNotNull(camada)
        voltar()
        assertEquals("fecha a tradução", null, camada)
    }

    @Test fun `segurar o botao abre o painel de escrever em ingles`() {
        botao!!.performLongClick()
        assertEquals(PainelEscrever::class.java.name, shadowOf(app).nextStartedActivity.component?.className)
    }

    @Test fun `o atalho do painel rapido fecha o painel e traduz o que esta embaixo dele`() {
        Robolectric.setupService(AtalhoNoPainelRapido::class.java).onClick()
        assertEquals(listOf(AccessibilityService.GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE), shadowOf(servico).globalActionsPerformed)
        esperar()
        assertEquals("o painel ainda está fechando", null, camada)
        esperar(1_000)
        tela.esperar("O motorista chegou tarde.")
        servico.onUnbind(null)
        assertEquals("desligado na Acessibilidade", null, pecas.botaoNaTela)
    }

    @Test fun `ver no dicionario abre o app na palavra`() {
        pecas.preferencias.mudar { it.copy(modo = com.inglesnatela.app.dados.ModoDoBotao.PALAVRA, boasVindasVistas = true) }
        botao!!.performClick()
        tela.waitUntil(15_000) { esperar(); existe("Fechar a tradução") }
        ligado.abrirNoDicionario("driver", Lingua.EN)
        esperar()
        assertEquals("a tradução sai da frente", null, camada)
        val pedido = shadowOf(app).nextStartedActivity
        assertEquals(AtividadePrincipal::class.java.name, pedido.component?.className)
        val atividade = Robolectric.buildActivity(AtividadePrincipal::class.java, pedido).setup()
        assertEquals(Aba.DICIONARIO, atividade.get().modelo.aba)
        tela.esperar("motorista", parte = true)
        atividade.newIntent(AtividadePrincipal.naPalavra(app, "load", Lingua.EN))
        tela.esperar("carga", parte = true)
        atividade.pause().stop().destroy()
    }

    @Test fun `esconder o botao diz como trazer de volta`() {
        ligado.esconder()
        esperar()
        assertEquals(null, botao)
        assertFalse(pecas.preferencias.ajustes.value.botaoVisivel)
        assertTrue(ShadowToast.getTextOfLatestToast(), "Ajustes" in ShadowToast.getTextOfLatestToast())
    }

    @Test fun `o microfone e pedido por uma tela invisivel e a traducao espera`() {
        traduzir()
        var respondeu = false
        ligado.pedirMicrofone { respondeu = true }
        esperar()
        assertEquals("nada pode cobrir o pedido do Android", null, camada)
        val pedido = shadowOf(app).nextStartedActivity
        assertEquals(AtividadeDoMicrofone::class.java.name, pedido.component?.className)
        aconteceu(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED, "com.google.android.permissioncontroller")
        val atividade = Robolectric.buildActivity(AtividadeDoMicrofone::class.java, pedido).setup()
        atividade.get().finish()
        atividade.pause().stop().destroy()
        esperar()
        assertTrue(respondeu)
        assertNotNull("a tradução continua onde estava", camada)
    }
}

package com.inglesnatela.app.flutuante

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.geometry.Offset
import com.inglesnatela.app.Pecas
import com.inglesnatela.app.PecasDeTeste
import com.inglesnatela.app.dados.ModoDoBotao
import com.inglesnatela.app.nucleo.Lingua
import com.inglesnatela.app.telas.LocalPecas
import com.inglesnatela.app.telas.Tema
import com.inglesnatela.app.telas.esperar
import com.inglesnatela.app.telas.tocarNaPalavra
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class CamadaDeTraducaoTest {
    @get:Rule val tela = createComposeRule()
    private lateinit var pecas: Pecas
    private lateinit var controle: ControleDaTela
    private lateinit var deBaixo: TelaDeMentira
    private val escopo = CoroutineScope(Dispatchers.Unconfined + Job())
    private val bolha = Area(930, 900, 1067, 1037)
    private var noDicionario: Pair<String, Lingua>? = null

    @Before fun montar() { pecas = PecasDeTeste.montar() }
    @After fun parar() { escopo.coroutineContext[Job]!!.cancel() }

    private fun mostrar(app: (android.content.Context, Int, Int) -> TelaDeMentira = TelaDeMentira::cargas, ler: (suspend (() -> Unit) -> Leitura)? = null) {
        val medida = RuntimeEnvironment.getApplication().resources.displayMetrics
        deBaixo = app(RuntimeEnvironment.getApplication(), medida.widthPixels, medida.heightPixels)
        controle = ControleDaTela(pecas, escopo, ler ?: { fotografei -> fotografei(); deBaixo.ler() })
        val livre = deBaixo.area.copy(topo = 60, base = deBaixo.altura - 60)
        tela.setContent { CompositionLocalProvider(LocalPecas provides pecas) { Tema { CamadaDeTraducao(controle, livre, bolha, { p, l -> noDicionario = p to l }) } } }
        tela.runOnUiThread { controle.tocouNoBotao() }
        tela.waitForIdle()
    }

    private fun existe(texto: String) = tela.onAllNodes(hasText(texto) or hasContentDescription(texto)).fetchSemanticsNodes().isNotEmpty()
    private fun palavra(p: String) = palavrasDaTela(deBaixo.ler().textos).first { it.texto == p }.area
    private fun tocar(a: Area) = tela.onRoot().performTouchInput { click(Offset(a.meioX.toFloat(), a.meioY.toFloat())) }

    @Test fun `a traducao fica no lugar do original e o toque abre o cartao`() {
        mostrar()
        tela.esperar("Aceitar carga")
        val original = palavra("Accept").com(palavra("load"))
        val lugar = tela.onNodeWithText("Aceitar carga").fetchSemanticsNode().boundsInRoot
        assertTrue("$lugar fora de $original", abs(lugar.center.x - original.meioX) < 12 && abs(lugar.center.y - original.meioY) < 12)
        tocar(palavra("driver"))
        tela.esperar("The driver must arrive 15 minutes early.")
        tela.onNodeWithText("Ouvir").assertIsDisplayed()
        tela.onNodeWithContentDescription("Fechar o cartão").performClick()
        assertTrue(!existe("The driver must arrive 15 minutes early.") && existe("Aceitar carga"))
    }

    @Test fun `o texto desenhado tambem e traduzido`() {
        mostrar()
        tela.esperar("pago no mesmo dia", parte = true)
    }

    @Test fun `no cartao da frase cada palavra ainda pode ser tocada`() {
        mostrar()
        tocar(palavra("driver"))
        tela.onNodeWithText("The driver must arrive 15 minutes early.").tocarNaPalavra("driver")
        tela.esperar("motorista")
        tela.onNodeWithContentDescription("Voltar para a frase").performClick()
        tela.esperar("The driver must arrive 15 minutes early.")
    }

    @Test fun `no modo palavra um toque explica so aquela palavra`() {
        pecas.preferencias.mudar { it.copy(modo = ModoDoBotao.PALAVRA) }
        mostrar()
        assertTrue("a tela continua em inglês", !existe("Aceitar carga"))
        tocar(palavra("driver"))
        tela.esperar("motorista")
        tela.onNodeWithText("Ver tudo no dicionário").performClick()
        assertEquals("driver" to Lingua.EN, noDicionario)
    }

    @Test fun `a barra troca entre a tela inteira e uma palavra`() {
        mostrar()
        tela.esperar("Aceitar carga")
        tela.onNodeWithText("Palavra").performClick()
        assertTrue(!existe("Aceitar carga"))
        assertEquals(ModoDoBotao.PALAVRA, pecas.preferencias.ajustes.value.modo)
        tela.onNodeWithText("Tela").performClick()
        tela.esperar("Aceitar carga")
    }

    @Test fun `numa conversa nas duas linguas da para virar o sentido`() {
        mostrar(TelaDeMentira::conversa)
        tela.esperar("Ei, você está atrasado?")
        tela.onNodeWithContentDescription("Traduzir o português desta tela").performClick()
        tela.waitUntil(10_000) { existe("I'm stuck in traffic.") }
        assertTrue(!existe("Ei, você está atrasado?"))
        tela.onNodeWithContentDescription("Traduzir o inglês desta tela").performClick()
        tela.esperar("Ei, você está atrasado?")
    }

    @Test fun `o x fica no lugar do botao e fecha tudo`() {
        mostrar()
        val x = tela.onNodeWithContentDescription("Fechar a tradução").fetchSemanticsNode().boundsInRoot
        assertEquals(bolha.meioX.toFloat(), x.center.x, 2f)
        assertEquals(bolha.meioY.toFloat(), x.center.y, 2f)
        tocar(bolha)
        assertEquals(Parado, controle.estado.value)
        assertTrue(!existe("Aceitar carga"))
    }

    @Test fun `arrastar fecha, para a pessoa poder rolar o app`() {
        mostrar()
        tela.onRoot().performTouchInput { swipeUp(startY = 1800f, endY = 1200f) }
        assertEquals(Parado, controle.estado.value)
    }

    @Test fun `enquanto le, da para desistir`() {
        mostrar(ler = { fotografei -> fotografei(); awaitCancellation() })
        tela.onNodeWithText("Lendo a tela…").assertIsDisplayed()
        tela.onNodeWithContentDescription("Fechar a tradução").performClick()
        assertEquals(Parado, controle.estado.value)
    }

    @Test fun `o aviso explica e some sozinho`() {
        tela.mainClock.autoAdvance = false
        mostrar(ler = { fotografei -> fotografei(); Leitura(deBaixo.area, emptyList()) })
        tela.mainClock.advanceTimeBy(500)
        tela.onNodeWithText("Não achei texto nesta tela.").assertIsDisplayed()
        tela.mainClock.advanceTimeBy(6_000)
        assertEquals(Parado, controle.estado.value)
    }

    @Test fun `o cartao nunca tampa o que foi tocado`() {
        val livre = Area(0, 60, 1000, 1900)
        for (y in 80..1800 step 120) {
            val tocado = Area(300, y, 420, y + 60)
            val lugar = lugarDoCartao(livre, tocado, folga = 20)
            assertEquals("em $y", 0L, lugar.area.cruzada(tocado).tamanho)
            assertTrue("baixo demais em $y: ${lugar.area}", lugar.area.altura >= livre.altura * 2 / 5)
        }
        val deitada = Area(60, 40, 1900, 1000)
        for (x in 80..1700 step 120) {
            val lugar = lugarDoCartao(deitada, Area(x, 500, x + 100, 560), folga = 20)
            assertEquals("em $x", 0L, lugar.area.cruzada(Area(x, 500, x + 100, 560)).tamanho)
            assertEquals("deitado sobra pouca altura: usa toda", deitada.altura, lugar.area.altura)
        }
        assertTrue("cabe dos dois lados: fica perto do dedo, embaixo", lugarDoCartao(livre, Area(300, 850, 420, 910), 20).embaixo)
    }

    @Test fun `o cartao usa a letra escolhida no app`() {
        fun altura(): Int { tocar(palavra("driver")); tela.esperar("The driver must arrive 15 minutes early."); return tela.onNodeWithText("The driver must arrive 15 minutes early.").fetchSemanticsNode().size.height }
        mostrar()
        val normal = altura()
        tela.onNodeWithContentDescription("Fechar o cartão").performClick()
        pecas.preferencias.mudar { it.copy(letra = 0.6f) }
        assertTrue(altura() < normal * 0.75f)
    }
}

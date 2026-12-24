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
import androidx.compose.ui.semantics.SemanticsProperties
import com.inglesnatela.app.Pecas
import com.inglesnatela.app.PecasDeTeste
import com.inglesnatela.app.dados.ModoDoBotao
import com.inglesnatela.app.nucleo.Lingua
import com.inglesnatela.app.telas.LocalPecas
import com.inglesnatela.app.telas.Tema
import com.inglesnatela.app.telas.esperar
import com.inglesnatela.app.telas.tocarNaPalavra
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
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
    private var bolha = Area(964, 900, 1069, 1005)
    private var noDicionario: Pair<String, Lingua>? = null

    @Before fun montar() { pecas = PecasDeTeste.montar() }
    @After fun parar() { escopo.coroutineContext[Job]!!.cancel() }

    private fun mostrar(app: (android.content.Context, Int, Int) -> TelaDeMentira = TelaDeMentira::cargas, ler: (suspend (() -> Unit) -> Leitura)? = null) {
        val medida = RuntimeEnvironment.getApplication().resources.displayMetrics
        deBaixo = app(RuntimeEnvironment.getApplication(), medida.widthPixels, medida.heightPixels)
        controle = ControleDaTela(pecas, escopo, ler = ler ?: { fotografei -> fotografei(); deBaixo.ler() })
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
        tela.onNodeWithContentDescription("Ouvir").assertIsDisplayed()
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
        assertTrue("o resto só aparece quando pedido", !existe("Ver tudo no dicionário"))
        tela.onNodeWithText("mais").performClick()
        tela.esperar("Ver tudo no dicionário")
        tela.onNodeWithText("Ver tudo no dicionário").performScrollTo().performClick()
        assertEquals("driver" to Lingua.EN, noDicionario)
    }

    @Test fun `da para trocar entre a tela inteira e uma palavra`() {
        mostrar()
        tela.esperar("Aceitar carga")
        tela.onNodeWithContentDescription("Traduzir uma palavra por vez").performClick()
        assertTrue(!existe("Aceitar carga"))
        assertEquals(ModoDoBotao.PALAVRA, pecas.preferencias.ajustes.value.modo)
        tela.onNodeWithContentDescription("Traduzir a tela toda").performClick()
        tela.esperar("Aceitar carga")
    }

    @Test fun `sem cartao aberto a sobreposicao e so uma coluna fina no lugar do botao`() {
        mostrar(TelaDeMentira::conversa)
        tela.esperar("Ei, você está atrasado?")
        val x = tela.onNodeWithContentDescription("Fechar a tradução").fetchSemanticsNode().boundsInRoot
        val modos = tela.onNodeWithTag("modos").fetchSemanticsNode().boundsInRoot
        assertEquals("da largura do botão", x.width, modos.width, 1f)
        assertEquals("na mesma coluna", x.left, modos.left, 1f)
        assertTrue("logo embaixo: $x $modos", modos.top - x.bottom in 0f..20f)
        assertTrue("três ícones em ${modos.height} px", modos.height <= x.height * 2.8f)
    }

    @Test fun `com o botao no pe da tela a coluna sobe`() {
        bolha = Area(964, 2100, 1069, 2205)
        mostrar()
        val x = tela.onNodeWithContentDescription("Fechar a tradução").fetchSemanticsNode().boundsInRoot
        val modos = tela.onNodeWithTag("modos").fetchSemanticsNode().boundsInRoot
        assertTrue("logo em cima: $x $modos", x.top - modos.bottom in 0f..20f)
    }

    @Test fun `o cartao e pequeno e fica colado no que foi tocado`() {
        fun altura(o: String) = with(tela.density) { tela.onNodeWithTag("cartao").fetchSemanticsNode().boundsInRoot.also { a -> assertTrue("$o: $a longe do toque", a.top - palavra("driver").base in 0f..60f) }.height.toDp().value }
        mostrar()
        tocar(palavra("driver"))
        tela.esperar("The driver must arrive 15 minutes early.")
        assertTrue("frase: ${altura("frase")} dp", altura("frase") <= 180f)
        tela.onNodeWithContentDescription("Fechar o cartão").performClick()
        tela.onNodeWithContentDescription("Traduzir uma palavra por vez").performClick()
        tocar(palavra("driver"))
        tela.esperar("motorista")
        assertTrue("palavra: ${altura("palavra")} dp", altura("palavra") <= 130f)
    }

    @Test fun `mesmo aberto inteiro o cartao deixa metade da tela livre`() {
        mostrar()
        tocar(palavra("driver"))
        tela.esperar("The driver must arrive 15 minutes early.")
        tela.onNodeWithText("mais").performClick()
        tela.waitForIdle()
        assertTrue(tela.onNodeWithTag("cartao").fetchSemanticsNode().size.height <= deBaixo.altura / 2)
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
        assertTrue("quem usa o leitor de tela fica sabendo", tela.onNodeWithContentDescription("Fechar a tradução").fetchSemanticsNode().config[SemanticsProperties.StateDescription] == "Lendo a tela")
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
        for (livre in listOf(Area(0, 60, 1000, 1900), Area(60, 40, 1900, 1000))) for (y in livre.topo + 20..livre.base - 100 step 60) for (x in livre.esquerda + 10..livre.direita - 130 step 150) {
            val tocado = Area(x, y, x + 120, y + 60)
            val lugar = lugarDoCartao(livre, tocado, folga = 20, largura = 700)
            assertEquals("em $tocado", 0L, lugar.area.cruzada(tocado).tamanho)
            assertEquals("fora da tela em $tocado: ${lugar.area}", 1f, livre.cobre(lugar.area))
            assertEquals(700, lugar.area.largura)
            assertTrue("sem altura em $tocado: ${lugar.area}", lugar.area.altura in livre.altura * 2 / 5..livre.altura / 2)
            assertEquals("colado em $tocado", 20, if (lugar.embaixo) lugar.area.topo - tocado.base else tocado.topo - lugar.area.base)
        }
        val livre = Area(0, 60, 1000, 1900)
        assertTrue("cabe dos dois lados: embaixo, que a mão não cobre a frase", lugarDoCartao(livre, Area(300, 850, 420, 910), 20, 700).embaixo)
        val inteiro = lugarDoCartao(livre, Area(20, 80, 980, 1880), 20, 700)
        assertTrue("de um texto do tamanho da tela o cartão tampa um pedaço: ${inteiro.area}", livre.cobre(inteiro.area) == 1f && inteiro.area.altura >= livre.altura / 4)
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

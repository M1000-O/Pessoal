package com.inglesnatela.app.flutuante

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import android.view.WindowManager
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.inglesnatela.app.Pecas
import com.inglesnatela.app.PecasDeTeste
import com.inglesnatela.app.dados.ModoDoBotao
import com.inglesnatela.app.telas.LocalPecas
import com.inglesnatela.app.telas.Tema
import com.inglesnatela.app.telas.esperar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File

/** Fotos do botão flutuante trabalhando por cima de outros apps. Só com -Pimagens. */
@RunWith(RobolectricTestRunner::class)
abstract class ImagensDoBotao(private val nome: String, aparelho: String, letra: Float = 1f) {
    @get:Rule val tela = createComposeRule()
    private val pasta = File(System.getProperty("pasta.do.app"), "build/imagens").apply { mkdirs() }

    init {
        assumeTrue("Só com -Pimagens", System.getProperty("imagens") != null)
        org.robolectric.shadows.ShadowLog.stream = System.out
        RuntimeEnvironment.setQualifiers(aparelho)
        RuntimeEnvironment.setFontScale(letra)
    }

    private val app = RuntimeEnvironment.getApplication()
    private val pecas: Pecas = PecasDeTeste.montar()
    private lateinit var deBaixo: TelaDeMentira

    private fun abrir(montar: (Context, Int, Int) -> TelaDeMentira, modo: ModoDoBotao, comFoto: Boolean = true) {
        val m = app.resources.displayMetrics
        fun dp(v: Int) = (v * m.density).toInt()
        deBaixo = montar(app, m.widthPixels, m.heightPixels)
        pecas.preferencias.mudar { it.copy(modo = modo) }
        val livre = deBaixo.area.copy(topo = dp(24), base = deBaixo.altura - dp(24))
        val bolha = LugarDaBolha(livre, dp(40), dp(4)).em(1f, 0.4f)
        val controle = ControleDaTela(pecas, CoroutineScope(Dispatchers.Main.immediate), { ColunaDoBotao(livre, bolha, it, m.density).inteira }) { fotografei -> fotografei(); deBaixo.ler(comFoto) }
        tela.setContent { CompositionLocalProvider(LocalPecas provides pecas) { Tema { CamadaDeTraducao(controle, livre, bolha, { _, _ -> }) } } }
        tela.runOnUiThread { controle.tocouNoBotao() }
        tela.waitForIdle()
    }

    private fun foto(qual: String) {
        tela.waitForIdle()
        val janela = (tela.onRoot().fetchSemanticsNode().root as ViewRootForTest).view.rootView
        val imagem = Bitmap.createBitmap(janela.width, janela.height, Bitmap.Config.ARGB_8888)
        tela.runOnUiThread {
            val c = Canvas(imagem)
            c.drawBitmap(deBaixo.imagem, 0f, 0f, null)
            janela.background = null
            janela.draw(c)
        }
        File(pasta, "$nome-$qual.png").outputStream().use { imagem.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun tocar(palavra: String) = palavrasDaTela(deBaixo.ler().textos).first { it.texto == palavra }.area.let { a -> tela.onRoot().performTouchInput { click(Offset(a.meioX.toFloat(), a.meioY.toFloat())) } }

    @Test fun cargas() {
        File(pasta, "$nome-botao-antes.png").outputStream().use { app.resources.displayMetrics.let { m -> TelaDeMentira.cargas(app, m.widthPixels, m.heightPixels) }.imagem.compress(Bitmap.CompressFormat.PNG, 100, it) }
        abrir(TelaDeMentira::cargas, ModoDoBotao.TELA_INTEIRA)
        foto("botao-tela")
        tocar("driver")
        tela.esperar("The driver must arrive 15 minutes early.")
        foto("botao-frase")
        tela.onNodeWithText("mais").performClick()
        foto("botao-frase-inteira")
        tela.onNodeWithContentDescription("Fechar o cartão").performClick()
        // Com o celular deitado ela fica fora da tela.
        if (palavrasDaTela(deBaixo.ler().textos).none { it.texto == "trailer" && it.area.base < deBaixo.altura }) return
        tocar("trailer")
        tela.esperar("Make sure the trailer", parte = true)
        foto("botao-frase-longa")
    }

    @Test fun palavra() {
        abrir(TelaDeMentira::cargas, ModoDoBotao.PALAVRA)
        foto("botao-palavras")
        tocar("driver")
        tela.esperar("motorista")
        foto("botao-palavra")
        tela.onNodeWithText("mais").performClick()
        foto("botao-palavra-inteira")
        tela.onNodeWithContentDescription("Fechar o cartão").performClick()
        tocar(palavrasDaTela(deBaixo.ler().textos).last { it.area.base < deBaixo.altura - 100 }.texto)
        tela.waitForIdle()
        foto("botao-palavra-embaixo")
    }

    @Test fun conversa() {
        abrir(TelaDeMentira::conversa, ModoDoBotao.TELA_INTEIRA)
        foto("botao-conversa")
    }

    /** O painel de verdade, com um teclado de mentira embaixo dele. */
    private fun painel(qual: String, pedido: Intent, teclado: Boolean, usar: () -> Unit) {
        val m = app.resources.displayMetrics
        val alto = if (teclado) (m.heightPixels * 0.42f).toInt() else 0
        val atividade = Robolectric.buildActivity(PainelEscrever::class.java, pedido).setup()
        val janela = atividade.get().window.decorView
        tela.runOnUiThread { ViewCompat.dispatchApplyWindowInsets(janela, WindowInsetsCompat.Builder().setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, alto)).setVisible(WindowInsetsCompat.Type.ime(), teclado).build()) }
        usar()
        tela.waitForIdle()
        val imagem = Bitmap.createBitmap(m.widthPixels, m.heightPixels, Bitmap.Config.ARGB_8888)
        tela.runOnUiThread {
            val c = Canvas(imagem)
            c.drawBitmap(TelaDeMentira.conversa(app, m.widthPixels, m.heightPixels).imagem, 0f, 0f, null)
            janela.draw(c)
            c.drawRect(0f, (m.heightPixels - alto).toFloat(), m.widthPixels.toFloat(), m.heightPixels.toFloat(), Paint().apply { color = Color.rgb(60, 64, 67) })
        }
        File(pasta, "$nome-$qual.png").outputStream().use { imagem.compress(Bitmap.CompressFormat.PNG, 100, it) }
        atividade.pause().stop().destroy()
    }

    private fun selecionado(texto: String) = Intent(Intent.ACTION_PROCESS_TEXT).setType("text/plain").putExtra(Intent.EXTRA_PROCESS_TEXT, texto).putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, true)

    @Test fun painelDeEscrever() {
        painel("painel-vazio", PainelEscrever.pedido(app), teclado = true) {}
        painel("painel-escrever", PainelEscrever.pedido(app), teclado = true) {
            tela.onNode(hasSetTextAction()).performTextInput("O motorista chegou tarde.")
            tela.esperar("The driver arrived late.")
            tela.waitUntil(15_000) { tela.onAllNodes(hasContentDescription("Pronúncia", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        }
        painel("painel-inteiro", PainelEscrever.pedido(app), teclado = false) {
            tela.onNode(hasSetTextAction()).performTextInput("O motorista chegou tarde.")
            tela.esperar("The driver arrived late.")
            tela.onNodeWithText("mais").performClick()
        }
        painel("painel-selecionado", selecionado("Make sure the trailer is sealed before you leave the yard. If the seal is broken, call support right away."), teclado = false) { tela.esperar("Certifique-se", parte = true) }
        painel("painel-palavra", selecionado("driver"), teclado = false) { tela.esperar("motorista") }
    }

    @Test fun semFoto() {
        abrir(TelaDeMentira::cargas, ModoDoBotao.TELA_INTEIRA, comFoto = false)
        foto("botao-sem-foto")
    }

    @Test fun bolha() {
        val lado = (40 * app.resources.displayMetrics.density).toInt()
        val nada = object : Bolha.AoUsar { override fun tocar() {}; override fun segurar() {}; override fun esconder() {}; override fun mudarDeLugar(x: Float, y: Float) {} }
        val b = Bolha(app, app.getSystemService(Context.WINDOW_SERVICE) as WindowManager, nada).also { it.mostrar(Area(0, 0, 1000, 2000), 1f, 0.4f) }
        val imagem = Bitmap.createBitmap(lado * 3, lado * 2, Bitmap.Config.ARGB_8888)
        b.janela.measure(View.MeasureSpec.makeMeasureSpec(lado, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(lado, View.MeasureSpec.EXACTLY))
        b.janela.layout(0, 0, lado, lado)
        Canvas(imagem).run { drawColor(Color.rgb(240, 240, 240)); translate(lado * 1f, lado * 0.5f); b.janela.draw(this) }
        File(pasta, "$nome-botao-bolha.png").outputStream().use { imagem.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}

class ImagensDoBotaoComumTest : ImagensDoBotao("comum", "w411dp-h891dp-420dpi")
class ImagensDoBotaoPequenoTest : ImagensDoBotao("pequeno", "w320dp-h568dp-xhdpi")
class ImagensDoBotaoLetraGrandeTest : ImagensDoBotao("letra-grande", "w360dp-h740dp-xhdpi", 1.6f)
class ImagensDoBotaoDeitadoTest : ImagensDoBotao("deitado", "w740dp-h360dp-land-xhdpi")

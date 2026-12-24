package com.inglesnatela.app.telas

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.WindowManager
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.inglesnatela.app.Pecas
import com.inglesnatela.app.PecasDeTeste
import com.inglesnatela.app.nucleo.treino.DIA
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import kotlin.math.roundToInt
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File

/**
 * Tira uma foto de cada tela em vários tamanhos, para conferir a olho. Só roda quando pedido:
 * ./gradlew :app:testDebugUnitTest --tests '*Imagens*' -Pimagens
 */
@RunWith(RobolectricTestRunner::class)
abstract class Imagens(private val nome: String, aparelho: String, letra: Float = 1f) {
    @get:Rule val tela = createComposeRule()
    private val pasta = File(System.getProperty("pasta.do.app"), "build/imagens").apply { mkdirs() }

    init {
        assumeTrue("Só com -Pimagens", System.getProperty("imagens") != null)
        RuntimeEnvironment.setQualifiers(aparelho)
        RuntimeEnvironment.setFontScale(letra)
    }

    private fun preparar(mudar: (Pecas) -> Unit = {}): Pecas = PecasDeTeste.montar().also { p -> p.preferencias.mudar { it.copy(boasVindasVistas = true, nivel = "A1") }; mudar(p) }

    /** O que está em cima da tela, com a folha aberta se houver. */
    private fun foto(qual: String) {
        tela.waitForIdle()
        val janelas = tela.onAllNodes(isRoot()).fetchSemanticsNodes().map { (it.root as ViewRootForTest).view.rootView }.distinct()
            .sortedBy { (it.layoutParams as WindowManager.LayoutParams).type }
        val imagem = Bitmap.createBitmap(janelas[0].width, janelas[0].height, Bitmap.Config.ARGB_8888)
        tela.runOnUiThread { for (j in janelas) j.draw(Canvas(imagem)) }
        File(pasta, "$nome-$qual.png").outputStream().use { imagem.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun existe(texto: String) = tela.onAllNodes(hasText(texto)).fetchSemanticsNodes().isNotEmpty()
    private fun escrever(texto: String) = tela.onNode(hasSetTextAction()).performTextInput(texto)

    @Test fun traduzir() {
        val p = preparar()
        tela.setContent { AppInteiro(p) }
        foto("traduzir-vazia")
        escrever("I'm looking forward to it. The driver turned down the load.")
        tela.esperar("Salvar")
        foto("traduzir")
        tela.onNodeWithText("Palavra por palavra").performScrollTo().performClick()
        tela.esperar("motorista")
        tela.onNodeWithText("motorista").performScrollTo()
        foto("traduzir-palavras")
    }

    @Test fun palavra() {
        val p = preparar()
        tela.setContent { AppInteiro(p) }
        escrever("I saw him yesterday.")
        tela.esperar("Salvar")
        tela.onNode(hasText("I saw him yesterday.") and !hasSetTextAction()).performScrollTo().tocarNaPalavra("saw")
        tela.esperar("passado de see")
        foto("palavra")
    }

    @Test fun dicionario() {
        val p = preparar()
        tela.setContent { AppInteiro(p, Aba.DICIONARIO) }
        foto("dicionario-vazio")
        escrever("lo")
        tela.esperar("load")
        foto("dicionario-lista")
        tela.onNode(hasSetTextAction()).performTextReplacement("see")
        tela.esperar("ver", parte = true)
        tela.onNode(hasText("see") and !hasSetTextAction()).performClick()
        tela.esperar("Ouvir")
        foto("dicionario-verbete")
    }

    @Test fun treinar() {
        val p = preparar {
            it.preferencias.mudar { a -> a.copy(novasPorDia = 3) }
            for ((i, par) in listOf("load" to "carga", "driver" to "motorista", "I'm looking forward to it." to "Estou ansioso por isso.").withIndex()) {
                val s = it.banco.salvar(par.first, par.second, "toque", if (i == 0) "The load is ready for pickup." else null)
                it.banco.guardar(s.copy(proximo = System.currentTimeMillis() + (i * 3 - 3) * DIA, repeticoes = i * 2))
            }
        }
        tela.setContent { AppInteiro(p, Aba.TREINAR) }
        tela.esperar("Começar")
        foto("treinar")
        tela.onNodeWithText("Começar").performClick()
        val vistos = HashSet<String>()
        fun umaVez(qual: String) { if (vistos.add(qual)) foto(qual) }
        repeat(20) {
            tela.waitUntil("exercício não apareceu", 15_000) { listOf("Quero aprender", "Mostrar resposta", "Conferir", "Treino feito").any(::existe) }
            when {
                existe("Treino feito") -> return foto("treinar-fim")
                existe("Quero aprender") -> { umaVez("treinar-nova"); tela.onNodeWithText("Quero aprender").performClick() }
                else -> {
                    if (existe("Conferir")) { escrever("drivr"); umaVez("treinar-escrever"); tela.onNodeWithText("Conferir").performClick(); tela.esperar("Bom"); umaVez("treinar-conferida") }
                    else { tela.onNodeWithText("Mostrar resposta").performClick(); tela.esperar("Bom"); umaVez("treinar-resposta") }
                    tela.onNodeWithText("Bom").performClick()
                }
            }
        }
        error("o treino não terminou")
    }

    @Test fun ajustes() {
        val p = preparar()
        tela.setContent { AppInteiro(p, Aba.AJUSTES) }
        foto("ajustes")
        tela.onNodeWithText("Fontes e licenças").performScrollTo()
        foto("ajustes-fim")
        // A menor e a maior letra que o app oferece.
        for (letra in listOf(0.6f, 1.4f)) {
            p.preferencias.mudar { it.copy(letra = letra) }
            tela.onNodeWithText("Tamanho da letra").performScrollTo()
            foto("ajustes-${(letra * 100).roundToInt()}")
        }
    }

    @Test fun boasVindas() {
        val p = preparar { it.preferencias.mudar { a -> a.copy(boasVindasVistas = false) } }
        tela.setContent { AppInteiro(p) }
        tela.esperar("Continuar")
        foto("boas-vindas-1")
        tela.onNodeWithText("Continuar").performClick()
        foto("boas-vindas-2")
        tela.onNodeWithText("Continuar").performClick()
        foto("boas-vindas-3")
    }
}

class ImagensComumTest : Imagens("comum", "w411dp-h891dp-420dpi")
class ImagensPequenoTest : Imagens("pequeno", "w320dp-h568dp-xhdpi")
class ImagensLetraGrandeTest : Imagens("letra-grande", "w360dp-h740dp-xhdpi", 1.6f)
class ImagensDeitadoTest : Imagens("deitado", "w740dp-h360dp-land-xhdpi")
